#!/usr/bin/env python3
"""Экспорт проверяемых кадров лекции из Java CLI, без повторения правил автоматов."""
import json
import os
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parent
JAVA = str(Path(os.environ['JAVA_HOME']) / 'bin/java') if 'JAVA_HOME' in os.environ else 'java'
COMMAND = [JAVA, '-cp', str(ROOT / 'target/classes'), 'ru.mifi.practice.vol14.cells.CellsDemo']


def run(*args):
    return subprocess.check_output(COMMAND + [str(value) for value in args], text=True).splitlines()


def matrix_frames(command, name, selected):
    lines = run(command, name, max(selected))
    result = {'metadata': lines[0], 'frames': []}
    frame = None
    rows = []
    for line in lines[1:] + ['FRAME end']:
        if line.startswith('FRAME '):
            if frame in selected:
                result['frames'].append({
                    'generation': frame,
                    'rows': len(rows), 'cols': len(rows[0]),
                    'cells': [[row, col] for row, text in enumerate(rows)
                              for col, value in enumerate(text) if value == '1'],
                })
            frame = None if line == 'FRAME end' else int(line.split()[1])
            rows = []
        else:
            rows.append(line)
    return result


def export():
    result = {'coordinates': 'row grows down; col grows right; zero based', 'life': {}, 'rule': {}, 'ant': []}
    for name, selected in {
        'block': [0, 1, 2], 'beehive': [0, 1, 2], 'blinker': [0, 1, 2],
        'pulsar': [0, 1, 2, 3], 'glider': [0, 1, 2, 3, 4], 'lwss': [0, 1, 2, 3, 4],
        'gosper-gun': [0, 30, 60, 90], 'eater': [0, 1, 2],
        'eater-glider': [0, 16, 24, 28, 32, 36, 40],
    }.items():
        result['life'][name] = matrix_frames('life', name, selected)
    result['parity'] = matrix_frames('parity', 'tromino', [0, 1, 2, 4])
    for number in [0, 4, 30, 90, 110, 255]:
        lines = run('rule', number, 65, 20)
        result['rule'][str(number)] = {'metadata': lines[0], 'rows': lines[2::2]}
    for step in list(range(11)) + [200, 2000, 7000, 11000, 11104]:
        lines = run('ant', step)
        position = [int(value) for value in lines[2].split()[1:]]
        result['ant'].append({'step': step, 'row': position[0], 'col': position[1],
                              'direction': position[2],
                              'black': [[int(value) for value in line.split()[1:]] for line in lines[3:]]})
    return result


if __name__ == '__main__':
    if len(sys.argv) != 2:
        raise SystemExit('Использование: python3 export-lecture-frames.py <выходной.json>')
    output = Path(sys.argv[1])
    output.write_text(json.dumps(export(), ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    print(output.resolve())
