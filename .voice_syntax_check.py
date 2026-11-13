import pathlib
import re

root = pathlib.Path(r"D:\WorkTools\Project\Minecraft\plugins\spigot\1.12.2\SOYSLinkTeam")
src = (root / "web" / "src" / "soyslinkteam" / "pages" / "Voice.vue").read_text(encoding="utf-8")
m = re.search(r"<script>(.*?)</script>", src, re.S)
if not m:
    raise SystemExit("NO_SCRIPT_BLOCK")
code = m.group(1)
(root / ".voice_syntax_check.mjs").write_text(code, encoding="utf-8")
print("EXTRACTED_CHARS", len(code))
