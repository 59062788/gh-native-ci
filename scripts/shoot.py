#!/usr/bin/env python3
"""在模拟器里登录、切页签并截图，用于验证原生界面真的能跑起来。"""
import os
import re
import subprocess
import sys
import time

OUT = "shots"
os.makedirs(OUT, exist_ok=True)


def sh(cmd):
    return subprocess.run(cmd, shell=True, capture_output=True, text=True)


def dump():
    for _ in range(6):
        r = sh("adb shell uiautomator dump /sdcard/ui.xml")
        if "dumped" in (r.stdout + r.stderr):
            break
        time.sleep(1)
    return sh("adb exec-out cat /sdcard/ui.xml").stdout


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
    sh("adb shell input tap %d %d" % ((box[0] + box[2]) // 2, (box[1] + box[3]) // 2))
    time.sleep(0.8)


def tap_text(text):
    for n in nodes(dump()):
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
    m = re.search(r"(\d+)x(\d+)", sh("adb shell wm size").stdout)
    return int(m.group(1)), int(m.group(2))


def swipe_up(times=2):
    w, h = size()
    for _ in range(times):
        sh("adb shell input swipe %d %d %d %d 280" % (w // 2, int(h * 0.72), w // 2, int(h * 0.30)))
        time.sleep(0.8)


def tap_tab(idx):
    """底部页签按坐标点（0今日/1考勤/2统计/3我的），比无障碍定位稳。"""
    w, h = size()
    x = int(w * (2 * idx + 1) / 8)
    y = int(h * 0.90)
    sh("adb shell input tap %d %d" % (x, y))
    time.sleep(0.8)


def main():
    time.sleep(3)
    shot("01-login")

    edits = [n for n in nodes(dump()) if "EditText" in n["cls"]]
    print("输入框数量", len(edits))
    if len(edits) < 2:
        sys.exit("找不到输入框")

    tap(edits[0]["box"])
    sh("adb shell input text 98000001")
    time.sleep(0.6)
    sh("adb shell input keyevent 61")  # TAB 切到密码框，避过键盘遮挡
    time.sleep(0.4)
    sh("adb shell input text 123456")
    time.sleep(0.6)
    sh("adb shell input keyevent 4")  # 收键盘
    time.sleep(1)

    if not tap_text("登录"):
        sh("adb shell input keyevent 66")
    time.sleep(6)
    shot("02-today")

    tap_tab(1)
    time.sleep(4)
    shot("03-attendance")
    swipe_up(3)
    shot("04-attendance-table")

    tap_tab(2)
    time.sleep(4)
    shot("05-stats")

    tap_tab(3)
    time.sleep(3)
    shot("06-mine")

    tap_tab(0)
    time.sleep(3)
    swipe_up(2)
    shot("07-today-bottom")


if __name__ == "__main__":
    main()