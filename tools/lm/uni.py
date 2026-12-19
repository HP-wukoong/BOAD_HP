import collections, sys
c = collections.Counter()
for fn in sys.argv[1:]:
    with open(fn, encoding='utf-8') as f:
        for line in f: c.update(line.split())
with open('work/uni_raw.tsv', 'w', encoding='utf-8') as o:
    for w, n in c.most_common():
        if n < 3: break
        o.write(f"{w}\t{n}\n")
print(len(c), sum(c.values()))
