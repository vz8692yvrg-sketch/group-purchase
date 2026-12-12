"""提取 docx 全部文字（段落 + 表格），用于快速查阅任务书等文档。"""
import sys

from docx import Document


def iter_block_items(doc):
    from docx.oxml.ns import qn
    from docx.table import Table
    from docx.text.paragraph import Paragraph

    body = doc.element.body
    for child in body.iterchildren():
        if child.tag == qn("w:p"):
            yield Paragraph(child, doc)
        elif child.tag == qn("w:tbl"):
            yield Table(child, doc)


def main(path):
    doc = Document(path)
    for block in iter_block_items(doc):
        if block.__class__.__name__ == "Paragraph":
            text = block.text.strip()
            if text:
                style = block.style.name if block.style is not None else ""
                prefix = f"[{style}] " if style.startswith("Heading") else ""
                print(prefix + text)
        else:
            for row in block.rows:
                cells = [c.text.strip().replace("\n", " ") for c in row.cells]
                line = " | ".join(cells).strip()
                if line.strip(" |"):
                    print("TABLE: " + line)


if __name__ == "__main__":
    main(sys.argv[1])
