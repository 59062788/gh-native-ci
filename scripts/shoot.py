#!/usr/bin/env python3
"""在模拟器里登录并截图四个页签，用于验证原生界面真的能跑起来。"""
import os
import re
import subprocess
import sys
import time

OUT = "shots"
os.makedirs(OUT, exist_ok=True)


def sh(cmd, **kw):
    return subprocess.run(cmd, shell=True, capture_output=True, text=True, **kw)


def dump():
    for _ in range(6):
        r = sh("adb shell uiautomator dump /sdcard/ui.xml")
        if "dumped" in (r.stdout + r.stderr):
            break
        time.sleep(1)
    xml = sh("adb exec-out cat /sdcard/ui.xml").stdout
    return xml


def nodes(xml):
    out = []
    for m in re.finditer(r"<node[^>]*>", xml):
        tag = m.group(0)
        cls = re.search(r'class="([^"]+)"', tag)
        txt = re.search(r'text="([^"]*)"', tag)
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
        if not b:
            continue
        out.append({
            "cls": cls.group(1) if cls else "",
            "text": txt.group(1) if txt else "",
            "box": tuple(int(x) for x in b.groups()),
        })
    return out


def tap(box):
    x = (box[0] + box[2]) // 2
    y = (box[1] + box[3]) // 2
    sh(f"adb shell input tap {x} {y}")
    time.sleep(0.8)


def tap_text(xml, text):
    for n in nodes(xml):
        if n["text"] == text:
            tap(n["box"])
            return True
    return False


def shot(name):
    path = f"{OUT}/{name}.png"
    with open(path, "wb") as f:
        f.write(subprocess.run("adb exec-out screencap -p", shell=True, capture_output=True).stdout)
    print("shot", path)


def size():
    r = sh("adb shell wm size").stdout
    m = re.search(r"(\d+)x(\d+)", r)
    return int(m.group(1)), int(m.group(2))


def main():
    time.sleep(3)
    shot("01-login")

    xml = dump()
    edits = [n for n in nodes(xml) if "EditText" in n["cls"]]
    print("edit count", len(edits))
    if len(edits) < 2:
        print(xml[:2000])
        sys.exit("找不到输入框")

    tap(edits[0]["box"])
    sh("adb shell input text 98000001")
    time.sleep(0.6)
    # 直接点第二个输入框经常被键盘挡住，用 TAB 切焦点更稳
    sh("adb shell input keyevent 61")
    time.sleep(0.4)
    sh("adb shell input text 123456")
    time.sleep(0.6)
    # 收起键盘，避免盖住登录按钮
    sh("adb shell input keyevent 4")
    time.sleep(1)

    xml = dump()
    if not tap_text(xml, "登录"):
        print("找不到登录按钮，尝试回车提交")
        sh("adb shell input keyevent 66")
    time.sleep(6)

    shot("02-today")
    w, h = size()
    y = int(h * 0.935)
    for i, name in enumerate(["03-attendance", "04-stats", "05-mine"]):
        x = int(w * (2 * (i + 1) + 1) / 8)
        sh(f"adb shell input tap {x} {y}")
        time.sleep(4)
        shot(name)

    # 考勤页向下滚，确认表格本体渲染出来了
    sh("adb shell input tap %d %d" % (int(w * 0.375), y))
    time.sleep(3)
    for _ in range(3):
        sh("adb shell input swipe %d %d %d %d 300" % (w // 2, int(h * 0.75), w // 2, int(h * 0.35)))
        time.sleep(0.6)
    shot("07-attendance-table")

    # 再滚一下今日排班看下半部分
    sh("adb shell input tap %d %d" % (int(w * 0.125), y))
    time.sleep(3)
    sh("adb shell input swipe %d %d %d %d 300" % (w // 2, int(h * 0.75), w // 2, int(h * 0.25)))
    time.sleep(1)
    sh("adb shell input swipe %d %d %d %d 300" % (w // 2, int(h * 0.75), w // 2, int(h * 0.25)))
    time.sleep(1)
    shot("06-today-scroll")


if __name__ == "__main__":
    main()