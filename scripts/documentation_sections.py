"""Read the individual source documents preserved in DOCUMENTATION.md."""
from pathlib import Path
import re
from urllib.parse import unquote, urlsplit


def documentation_sections(root: Path) -> dict[str, str]:
    text = (root / 'DOCUMENTATION.md').read_text(encoding='utf-8')
    sections = {}
    current = None
    for marker in re.finditer(r'^<!-- (BEGIN|END): (.+) -->$', text, re.MULTILINE):
        kind, name = marker.groups()
        if kind == 'BEGIN':
            if current is not None or name in sections:
                raise ValueError(f'DOCUMENTATION.md: nested or duplicate section {name}')
            current = name
            start = marker.end()
        else:
            if current != name:
                raise ValueError(f'DOCUMENTATION.md: unexpected end of section {name}')
            body = text[start:marker.start()].strip()
            if not body:
                raise ValueError(f'DOCUMENTATION.md: empty section {name}')
            sections[name] = body
            current = None
    if current is not None:
        raise ValueError(f'DOCUMENTATION.md: unclosed section {current}')
    return sections


def check_document_links(root: Path) -> None:
    """Check local links and named anchors in the two repository Markdown pages."""
    root = root.resolve()
    anchors = {}
    links = []
    for page in ('README.md', 'DOCUMENTATION.md'):
        text = (root / page).read_text(encoding='utf-8')
        # Ignore fenced examples, then collect explicit IDs and GitHub heading slugs.
        text = re.sub(r'(?ms)^ {0,3}(`{3,}|~{3,})[^\n]*\n.*?^ {0,3}\1[ \t]*$', '', text)
        ids = re.findall(r'^<a id="([^"]+)"></a>$', text, re.MULTILINE)
        anchors[page] = set(ids)
        if len(anchors[page]) != len(ids):
            raise ValueError(f'{page}: duplicate anchor')
        for title in re.findall(r'^#{1,6} (.+)$', text, re.MULTILINE):
            slug = re.sub(r'[^\w -]', '', title.strip().lower()).replace(' ', '-')
            anchors[page].add(slug)
        text = re.sub(r'`[^`\n]+`', '', text)
        # Match destinations independently of labels, which can span lines.
        for target in re.findall(r'\]\(([^)\n]+)\)', text):
            links.append((page, target))
        for target in re.findall(r'^\[[^]]+\]:\s+(\S+)', text, re.MULTILINE):
            links.append((page, target))

    for page, target in links:
        target = target.strip()
        if not target:
            continue
        href = target[1:].partition('>')[0] if target.startswith('<') else target.split(maxsplit=1)[0]
        url = urlsplit(href)
        if url.scheme or url.netloc:
            continue
        path = (root / (unquote(url.path) or page)).resolve()
        if not path.is_relative_to(root) or not path.exists():
            raise ValueError(f'{page}: missing local target {target}')
        name = path.relative_to(root).as_posix()
        if url.fragment and name in anchors and unquote(url.fragment) not in anchors[name]:
            raise ValueError(f'{page}: missing anchor {target}')
