#!/usr/bin/env python3
"""Turns switches on or off on the settings screen that is open: switch.py "People=on" "Files=off" """
import os, re, subprocess, sys, time

ADB = os.environ['A'].split()


def shell(command):
    return subprocess.run(ADB + ['shell', command], capture_output=True, text=True).stdout


def read():
    xml = shell('uiautomator dump /sdcard/u.xml >/dev/null 2>&1; cat /sdcard/u.xml')
    nodes = [dict(re.findall(r'([\w-]+)="([^"]*)"', node)) for node in re.findall(r'<node [^>]*>', xml)]
    for node in nodes:
        node['box'] = [int(n) for n in re.findall(r'\d+', node['bounds'])]
    return nodes


def find(nodes, name):
    label = next((n for n in nodes if n['text'] == name and n['box'][3] < 2250), None)
    if not label:
        return None
    y = (label['box'][1] + label['box'][3]) // 2
    return next((n for n in nodes if n['checkable'] == 'true' and n['box'][1] <= y <= n['box'][3]), None)


for name, wanted in (a.rsplit('=', 1) for a in sys.argv[1:]):
    last = None
    for swipe in ['540 1500 540 800'] * 8 + ['540 800 540 1500'] * 8:
        nodes = read()
        node = find(nodes, name)
        if node:
            break
        shell(f'input swipe {swipe} 250; sleep 0.5')
    if not node:
        print('NOT FOUND:', name)
        continue
    if (node['checked'] == 'true') != (wanted == 'on'):
        a, b, c, d = node['box']
        shell(f'input tap {c - 40} {(b + d) // 2}; sleep 0.8')
        node = find(read(), name)
    print(name, '=', 'on' if node and node['checked'] == 'true' else 'off')
