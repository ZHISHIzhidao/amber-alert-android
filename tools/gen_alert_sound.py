#!/usr/bin/env python3
"""生成应用自带的安珀警报音：853Hz + 960Hz 双音急促脉冲（16bit PCM WAV）。
用法：python3 tools/gen_alert_sound.py <输出.wav>
仅使用 Python 标准库，GitHub Actions 构建时若缺少音频资源会自动调用。"""
import math
import os
import struct
import sys
import wave

SR = 22050
DUR = 4.0  # 秒，循环播放


def envelope(i, n):
    t = i / SR
    pos = 0.0
    cycle = 2 * (0.55 + 0.15) + 0.40
    t = t % cycle
    if t < 0.55:
        v = 1.0
    elif t < 0.70:
        v = 0.0
    elif t < 1.25:
        v = 1.0
    elif t < 1.40:
        v = 0.0
    else:
        v = 0.0
    if v <= 0:
        return 0.0
    # 15ms 平滑升降，避免爆音
    edge = 0.015
    ph = t if t < 0.55 else t - 0.70
    if ph < edge:
        return ph / edge
    if ph > 0.55 - edge:
        return max(0.0, (0.55 - ph) / edge)
    return 1.0


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else "amber_alert.wav"
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    n = int(SR * DUR)
    frames = bytearray()
    for i in range(n):
        tt = i / SR
        tone = (math.sin(2 * math.pi * 853 * tt) + math.sin(2 * math.pi * 960 * tt)) * 0.5
        x = max(-1.0, min(1.0, tone * envelope(i, n) * 0.85))
        frames += struct.pack("<h", int(x * 32767))
    w = wave.open(out, "wb")
    w.setnchannels(1)
    w.setsampwidth(2)
    w.setframerate(SR)
    w.writeframes(bytes(frames))
    w.close()
    print("生成", out, n, "帧")


if __name__ == "__main__":
    main()
