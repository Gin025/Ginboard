import json
import time
from xml.sax.saxutils import escape

now = int(time.time() * 1000)
words = "Hôm nay trời đẹp quá, mình đi cà phê nhé. Số tài khoản của quán ở dưới bài viết này, nhớ chuyển trước 5 giờ chiều.".split()
items = [{"t": f"Mục {i}: " + " ".join(words[: 3 + i % len(words)]), "p": i % 40 == 0, "w": now - i * 3600_000, "s": i % 50 == 7} for i in range(600)]
print("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>")
print('<map>')
print('<string name="clips">' + escape(json.dumps(items, ensure_ascii=False)) + '</string>')
print('</map>')
