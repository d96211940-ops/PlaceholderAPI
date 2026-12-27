from pathlib import Path
import re
root=Path("src/ru/mot/papi")
s="".join((root/f).read_text() for f in ["PlaceholderAPI.java","Extra.java"])
keys=set(re.findall(r'"((?:mot|world|player|bedrock|inventory|server)_[a-z0-9_]+)"',s))
keys={k for k in keys if not k.endswith("_")}
keys.difference_update({"player_distance","player_same_world","player_self"})
keys.update("inventory_amount_diamond inventory_has_diamond_sword rel_player_name rel_player_distance rel_player_self rel_player_same_world math_2+2".split())
stats=set(re.findall('"([a-z_]+)"',(root/'Skills.java').read_text().split('static String duration')[0]))
stats.discard("first")
for prefix in ["session","playtime"]:
    for suffix in ["","_formatted","_short","_hms","_clock","_seconds","_minutes","_hours","_days"]:
        stats.add(prefix+suffix)
for p in ["skills","skils"]:
    keys.update(p+"_"+k for k in stats)
Path("resources/keys.txt").write_text("\n".join(sorted(keys))+"\n")
