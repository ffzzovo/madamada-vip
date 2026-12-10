#!/usr/bin/env python3
"""从解包目录组装 APK：resources.arsc 不压缩并 4 字节对齐（等价 zipalign -p 4 / -f 4）。

部分 aarch64 环境下 Android SDK 自带的 zipalign 是 x86-64 二进制，跑不起来；
这里手工构造对齐用的 local file header extra 字段（Android alignment extra id 0xD935）。

用法: package_apk.py <解包目录> <输出 apk>
"""
import os
import struct
import sys
import zipfile
import zlib

ALIGN_EXTRA_ID = 0xD935


def collect(src_dir):
    plan = []
    for dirpath, _dirnames, files in os.walk(src_dir):
        for f in files:
            full = os.path.join(dirpath, f)
            rel = os.path.relpath(full, src_dir).replace(os.sep, "/")
            if rel.startswith("META-INF/"):
                continue  # 签名目录由 apksigner 重新生成
            stored = rel == "resources.arsc"
            align = 4 if (rel.endswith(".arsc") or rel.endswith(".dex")) else 1
            plan.append((rel, full, not stored, align))
    order = {"AndroidManifest.xml": 0, "resources.arsc": 1}
    plan.sort(key=lambda x: (order.get(x[0], 99), x[0]))
    return plan


def build(src_dir, out_apk):
    plan = collect(src_dir)
    central = []

    with open(out_apk, "wb") as fp:
        for arcname, path, deflate, align in plan:
            raw = open(path, "rb").read()
            name_b = arcname.encode()
            crc = zlib.crc32(raw) & 0xFFFFFFFF
            method = 8 if deflate else 0
            body = raw
            if deflate:
                co = zlib.compressobj(9, zlib.DEFLATED, -15)
                body = co.compress(raw) + co.flush()

            extra = b""
            if align > 1:
                for _ in range(64):
                    off = fp.tell() + 30 + len(name_b) + len(extra)
                    pad = (-off) % align
                    if pad == 0:
                        break
                    if pad < 4:
                        extra += b"\x00" * pad
                    else:
                        payload = b"\x00" * (pad - 4)
                        extra += struct.pack("<HH", ALIGN_EXTRA_ID, len(payload)) + payload

            local_off = fp.tell()
            fp.write(struct.pack(
                "<IHHHHHIIIHH",
                0x04034B50, 20, 0, method, 0, 0x21,
                crc, len(body), len(raw), len(name_b), len(extra),
            ))
            fp.write(name_b)
            fp.write(extra)
            fp.write(body)
            central.append((name_b, crc, len(body), len(raw), method, local_off, len(extra)))

        cd_off = fp.tell()
        cd = b""
        for name_b, crc, csize, usize, method, local_off, exlen in central:
            cd += struct.pack(
                "<IHHHHHHIIIHHHHHII",
                0x02014B50, 20, 20, 0, method, 0, 0x21,
                crc, csize, usize, len(name_b), exlen,
                0, 0, 0, 0, local_off,
            )
            cd += name_b
            cd += b"\x00" * exlen
        fp.write(cd)
        fp.write(struct.pack(
            "<IHHHHIIH", 0x06054B50, 0, 0, len(central), len(central),
            len(cd), cd_off, 0,
        ))

    assert zipfile.ZipFile(out_apk).testzip() is None
    print("built %s (%d bytes, %d entries)" % (out_apk, os.path.getsize(out_apk), len(central)))


if __name__ == "__main__":
    build(sys.argv[1], sys.argv[2])
