#!/usr/bin/env python3
"""Патч app/build.gradle.kts: подпись release из env YASHIK_KEYSTORE / YASHIK_KEYSTORE_PASS.
Идемпотентно. Пароли в файл не пишутся — только System.getenv."""
import sys

SIGNING = """    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("YASHIK_KEYSTORE") ?: "")
            storePassword = System.getenv("YASHIK_KEYSTORE_PASS") ?: ""
            keyAlias = "yashik"
            keyPassword = System.getenv("YASHIK_KEYSTORE_PASS") ?: ""
        }
    }
"""


def main():
    path = sys.argv[1]
    with open(path, "r", encoding="utf-8") as f:
        text = f.read()
    changed = False
    if "signingConfigs" not in text:
        marker = "android {\n"
        if marker not in text:
            sys.exit("в build.gradle.kts нет android {: " + path)
        text = text.replace(marker, marker + SIGNING, 1)
        changed = True
    if 'signingConfig = signingConfigs.getByName("release")' not in text:
        marker = 'getByName("release") {\n'
        if marker not in text:
            sys.exit("в build.gradle.kts нет getByName(release): " + path)
        text = text.replace(
            marker,
            marker + '            signingConfig = signingConfigs.getByName("release")\n',
            1,
        )
        changed = True
    if changed:
        with open(path, "w", encoding="utf-8") as f:
            f.write(text)
        print("gradle patched: " + path)
    else:
        print("gradle already patched: " + path)


if __name__ == "__main__":
    main()
