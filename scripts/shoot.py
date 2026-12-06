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


LABELS = ["今日", "考勤", "统计", "我的"]
PKG = "com.aijwq.ghnative"


def open_tab(idx):
    """用启动参数指定页签，绕开触摸坐标在模拟器上的不确定性。"""
    sh("adb shell am start -n %s/.MainActivity --ei tab %d -f 0x20000000" % (PKG, idx))
    time.sleep(3.5)


def tab_box(idx):
    """在 dump 里找页签文字，返回可点区域（取其所在节点与本行高度合并）。"""
    label = LABELS[idx]
    for n in nodes(dump()):
        if n["text"] == label:
            return n["box"]
    return None


def tap_tab(idx):
    """优先用无障碍坐标点页签，找不到就按比例兜底。"""
    box = tab_box(idx)
    w, h = size()
    if box:
        print("tab", LABELS[idx], "box", box)
        tap(box)
    else:
        print("tab", LABELS[idx], "未定位，用比例兜底")
        x = int(w * (2 * idx + 1) / 8)
        for r in (0.93, 0.90, 0.95):
            sh("adb shell input tap %d %d" % (x, int(h * r)))
            time.sleep(0.8)
    sh("adb logcat -d -s GHSHELL | tail -3")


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

    print(sh("adb shell wm size; adb shell wm density").stdout)
    open_tab(1)
    shot("03-attendance")
    print(sh("adb logcat -d -s GHATT | tail -5").stdout)
    print("== 层级 ==")
    for n in nodes(dump()):
        if n["text"] in ("考勤", "今日", "统计", "我的", "姓名", "马超群"):
            print(n["text"], n["box"])
    swipe_up(3)
    shot("04-attendance-table")

    open_tab(2)
    shot("05-stats")

    open_tab(3)
    shot("06-mine")

    open_tab(0)
    swipe_up(2)
    shot("07-today-bottom")


if __name__ == "__main__":
    main()