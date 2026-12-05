#!/usr/bin/env python3
"""AADS-30: точечная правка готовой АиСД7 после генератора AADS-27."""
from pathlib import Path
import argparse
import copy
import hashlib
import json
import posixpath
import re
import zipfile
from defusedxml.minidom import parseString

BASE = Path(__file__).resolve().parents[1]
SOURCE_SHA = '8b978e6c706bf552da6dc6fbeddb7e6b2731a30eb757c01e19cf7467085bcfc1'
RED = '8F252C'
R = 'http://schemas.openxmlformats.org/officeDocument/2006/relationships'
BIMO = 'ppt/media/image10.png'


def relpart(part):
    return posixpath.join(posixpath.dirname(part), '_rels', posixpath.basename(part) + '.rels')


def relationships(data, part):
    dom = parseString(data[relpart(part)])
    return dom, {r.getAttribute('Id'): r for r in dom.getElementsByTagName('Relationship')}


def resolve(part, target):
    return posixpath.normpath(posixpath.join(posixpath.dirname(part), target))


def ordered(data):
    doc = parseString(data['ppt/presentation.xml'])
    _, rels = relationships(data, 'ppt/presentation.xml')
    return doc, [resolve('ppt/presentation.xml', rels[n.getAttribute('r:id')].getAttribute('Target'))
                 for n in doc.getElementsByTagName('p:sldIdLst')[0].getElementsByTagName('p:sldId')]


def text(node):
    return ''.join(c.data for n in node.getElementsByTagName('a:t') for c in n.childNodes if c.nodeType == c.TEXT_NODE)


def write_zip(path, data, info):
    with zipfile.ZipFile(path, 'w', zipfile.ZIP_DEFLATED) as out:
        for name in sorted(data):
            entry = copy.copy(info[name])
            out.writestr(entry, data[name])


def patch(source, output):
    assert source.resolve() != output.resolve(), 'Исходник не перезаписывается'
    assert hashlib.sha256(source.read_bytes()).hexdigest() == SOURCE_SHA, 'Другая исходная ревизия'
    with zipfile.ZipFile(source) as z:
        data = {n: z.read(n) for n in z.namelist()}
        info = {i.filename: i for i in z.infolist()}
    original = data.copy()
    pres, before = ordered(data)
    assert len(before) == 1486
    removed = before[1461]
    assert 'Практика Java: воспроизводим те же шаги' in text(parseString(data[removed]))
    # Удаляется один кадр вместе с его собственными notes; общие media не удаляются.
    notes_dom, notes_rels = relationships(data, removed)
    notes = [resolve(removed, n.getAttribute('Target')) for n in notes_rels.values()
             if n.getAttribute('Type').endswith('/notesSlide')]
    assert len(notes) == 1
    removed_parts = {removed, relpart(removed), notes[0], relpart(notes[0])}
    pdoc, prels = relationships(data, 'ppt/presentation.xml')
    rid = next(k for k, r in prels.items() if resolve('ppt/presentation.xml', r.getAttribute('Target')) == removed)
    sld = next(n for n in pres.getElementsByTagName('p:sldIdLst')[0].getElementsByTagName('p:sldId')
               if n.getAttribute('r:id') == rid)
    old_id = sld.getAttribute('id')
    sld.parentNode.removeChild(sld)
    for n in list(pres.getElementsByTagName('p14:sldId')):
        if n.getAttribute('id') == old_id:
            n.parentNode.removeChild(n)
    prels[rid].parentNode.removeChild(prels[rid])
    data['ppt/presentation.xml'] = pres.toxml(encoding='UTF-8')
    data[relpart('ppt/presentation.xml')] = pdoc.toxml(encoding='UTF-8')
    ct = parseString(data['[Content_Types].xml'])
    for node in list(ct.getElementsByTagName('Override')):
        if node.getAttribute('PartName').lstrip('/') in removed_parts:
            node.parentNode.removeChild(node)
    data['[Content_Types].xml'] = ct.toxml(encoding='UTF-8')
    for name in removed_parts:
        del data[name]
    _, after = ordered(data)
    assert len(after) == 1485 and after == before[:1461] + before[1462:]
    # Не допускаем оставшейся ссылки на удалённую slide-часть.
    for name, raw in data.items():
        if name.endswith('.rels'):
            owner = posixpath.join(posixpath.dirname(posixpath.dirname(name)), posixpath.basename(name)[:-5])
            for r in parseString(raw).getElementsByTagName('Relationship'):
                if r.getAttribute('TargetMode') != 'External':
                    assert resolve(owner, r.getAttribute('Target')) not in removed_parts, name
    bimo_hash = hashlib.sha256(data[BIMO]).hexdigest()
    # Эталон — существующий BMO в первом практическом кадре.
    template = parseString(data[before[87]])
    picture = template.getElementsByTagName('p:pic')[0]
    pt = []
    color_changed = []
    for number, part in enumerate(after, 1):
        raw = data[part]
        dom = parseString(raw)
        title_nodes = [s for s in dom.getElementsByTagName('p:sp') if text(s).strip().lower() == 'programming time!']
        if title_nodes:
            assert len(title_nodes) == 1
            title = title_nodes[0]
            colors = {x.getAttribute('val') for x in title.getElementsByTagName('a:srgbClr')}
            if colors != {RED}:
                # Заменяем только цвет в исходном XML фрагменте заголовка.
                def recolor(match):
                    fragment = match[0]
                    if 'Programming Time!' in fragment:
                        return re.sub(r'(<a:srgbClr\s+val=")[A-Fa-f0-9]+("\s*/>)', r'\g<1>' + RED + r'\2', fragment)
                    return fragment
                raw = re.sub(r'<p:sp>.*?</p:sp>', recolor, raw.decode(), flags=re.S).encode()
                color_changed.append(number)
                dom = parseString(raw)
            if not dom.getElementsByTagName('p:pic'):
                assert part == before[1463]
                # Убираем повтор заданий справа, заменяя его существующим Бимо.
                tree = dom.getElementsByTagName('p:spTree')[0]
                for shape in list(tree.getElementsByTagName('p:sp')):
                    value = text(shape)
                    if value.startswith('1. Выбрать старт') or value == 'Код и команды — в README модуля':
                        tree.removeChild(shape)
                pic = dom.importNode(picture, True)
                cnv = pic.getElementsByTagName('p:cNvPr')[0]
                cnv.setAttribute('id', '9000')
                cnv.setAttribute('name', 'Бимо — Programming Time')
                pic.getElementsByTagName('a:blip')[0].setAttribute('r:embed', 'rIdAADS30Bimo')
                off = pic.getElementsByTagName('a:off')[0]
                ext = pic.getElementsByTagName('a:ext')[0]
                old_w, old_h = int(ext.getAttribute('cx')), int(ext.getAttribute('cy'))
                off.setAttribute('x', str(round(5.75 * 914400)))
                off.setAttribute('y', str(round(1.7 * 914400)))
                ext.setAttribute('cx', str(round(2.75 * 914400)))
                ext.setAttribute('cy', str(round(2.75 * 914400 * old_h / old_w)))
                tree.appendChild(pic)
                raw = dom.toxml(encoding='UTF-8')
                rd, _ = relationships(data, part)
                node = rd.createElement('Relationship')
                for key, value in {'Id': 'rIdAADS30Bimo', 'Type': R + '/image', 'Target': '../media/image10.png'}.items():
                    node.setAttribute(key, value)
                rd.documentElement.appendChild(node)
                data[relpart(part)] = rd.toxml(encoding='UTF-8')
            dom = parseString(raw)
            title = next(s for s in dom.getElementsByTagName('p:sp') if text(s).strip().lower() == 'programming time!')
            assert {x.getAttribute('val') for x in title.getElementsByTagName('a:srgbClr')} == {RED}
            _, rels = relationships(data, part)
            media = [resolve(part, rels[p.getElementsByTagName('a:blip')[0].getAttribute('r:embed')].getAttribute('Target'))
                     for p in dom.getElementsByTagName('p:pic')]
            assert any(hashlib.sha256(data[m]).hexdigest() == bimo_hash for m in media)
            pt.append({'slide': number, 'part': part, 'color': RED, 'bimo_sha256': bimo_hash})
        raw = re.sub(rb'(?<=<a:t>)\d+ / 1486(?=</a:t>)', f'{number} / 1485'.encode(), raw)
        if 1385 <= number <= 1463:
            raw = re.sub(r'Клеточные автоматы · шаг \d+ из 80', f'Клеточные автоматы · шаг {number - 1384} из 79', raw.decode()).encode()
        if part == 'ppt/slides/slide3.xml':
            raw = raw.replace('Фурье — 1465'.encode(), 'Фурье — 1464'.encode())
        data[part] = raw
    assert len(pt) == 64
    if 'docProps/app.xml' in data:
        data['docProps/app.xml'] = data['docProps/app.xml'].replace(b'<Slides>1486</Slides>', b'<Slides>1485</Slides>')
    # Все notes оставшихся кадров и всё media сохраняются байт-в-байт.
    unchanged_notes = [n for n in original if n.startswith('ppt/notesSlides/') and n not in removed_parts]
    assert all(data[n] == original[n] for n in unchanged_notes)
    media = [n for n in original if n.startswith('ppt/media/')]
    assert all(data[n] == original[n] for n in media)
    write_zip(output, data, info)
    report = {'task': 'AADS-30', 'source_sha256': SOURCE_SHA,
              'output_sha256': hashlib.sha256(output.read_bytes()).hexdigest(),
              'slides_before': 1486, 'slides_after': 1485, 'block_range': [1385, 1463],
              'block_slides': 79, 'programming_time': pt, 'recolored': color_changed,
              'removed_slide': removed, 'removed_parts': sorted(removed_parts),
              'unchanged_notes_parts': len(unchanged_notes), 'unchanged_media_parts': len(media),
              'modified_parts': [n for n in data if n in original and data[n] != original[n]]}
    return report, after


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--source', required=True, type=Path)
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    report, after = patch(args.source, args.output)
    dest = BASE / 'docs/cells'
    (dest / 'AADS-30-audit.json').write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n')
    content = json.loads((dest / 'content.json').read_text())
    # Идентификаторы кадров стабильны; видимые порядковые номера уже новые.
    content = [dict(f, slide=after.index(f['part']) + 1, block_step=after.index(f['part']) - 1383)
               for f in content if f['part'] in after]
    assert len(content) == 79
    (dest / 'content.json').write_text(json.dumps(content, ensure_ascii=False, indent=2) + '\n')
    print(json.dumps({k: v for k, v in report.items() if k not in ['programming_time', 'modified_parts']}, ensure_ascii=False, indent=2))


if __name__ == '__main__':
    main()
