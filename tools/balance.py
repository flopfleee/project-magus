"""Reads the duels BalanceLab wrote and says which spells win more, or less, than they should.
Usage: python3 tools/balance.py duels.tsv [more.tsv ...] [--against before.tsv ...]

"worth" is how much likelier a mage is to win an even fight for having the spell instead of a typical one of its kind, with
everything else in both books allowed for (a logistic regression). That is fairer than the raw win rate."""
import math
import sys
import numpy as np


def read(paths):
    duels = []
    for path in paths:
        for line in open(path):
            part = line.rstrip("\n").split("\t")
            if len(part) != 10:
                continue
            sides = []
            for at in (4, 7):
                done = {}
                for one in filter(None, part[at + 2].split(",")):
                    name, casts, hits, damage = one.split(":")
                    done[name] = (int(casts), int(hits), float(damage))
                sides.append((part[at], part[at + 1].split(","), done))
            duels.append((part[0], int(part[1]), sides))
    return duels


def worth(duels):
    """Points on top of a 50% chance, and the margin of error, for everything a mage can bring."""
    names = sorted({s for d in duels for side in d[2] for s in side[1] + ["school_" + side[0]]})
    index = {n: i for i, n in enumerate(names)}
    fought = [d for d in duels if d[0] != "draw"]
    x = np.zeros((len(fought), len(names)))
    y = np.array([1.0 if d[0] == "a" else 0.0 for d in fought])
    for row, d in enumerate(fought):
        for sign, side in ((1, d[2][0]), (-1, d[2][1])):
            for s in side[1] + ["school_" + side[0]]:
                x[row, index[s]] += sign
    w = np.zeros(len(names))
    for _ in range(25):
        p = 1 / (1 + np.exp(-x @ w))
        grad = x.T @ (y - p) - 0.5 * w
        hess = (x * (p * (1 - p))[:, None]).T @ x + 0.5 * np.eye(len(names))
        step = np.linalg.solve(hess, grad)
        w += step
        if abs(step).max() < 1e-8:
            break
    # How sure each one is, compared with the average of those it might have been swapped for.
    cover = np.linalg.inv(hess)
    kind = kinds()
    error = np.zeros(len(names))
    for n, i in index.items():
        group = [index[m] for m in names if (kind.get(m, ("school",))[0]) == (kind.get(n, ("school",))[0])]
        v = np.zeros(len(names))
        v[group] = -1 / len(group)
        v[i] += 1
        error[i] = math.sqrt(v @ cover @ v)
    return {n: (w[i], error[i]) for n, i in index.items()}


def points(w):
    return 100 * (1 / (1 + math.exp(-w)) - 0.5)


def table(duels):
    marks = worth(duels)
    rows = {}
    for d in duels:
        for i, side in enumerate(d[2]):
            won = d[0] == "ab"[i]
            for s in side[1]:
                r = rows.setdefault(s, dict(n=0, won=0, casts=0, hits=0, damage=0.0))
                r["n"] += 1
                r["won"] += won
                r["casts"] += side[2].get(s, (0, 0, 0))[0]
                r["hits"] += side[2].get(s, (0, 0, 0))[1]
                r["damage"] += side[2].get(s, (0, 0, 0))[2]
    return rows, marks


def kinds():
    import os, re
    text = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "../src/main/java/flopfleee/projectmagus/magic/Spell.java")).read()
    return {m[0].lower(): (m[1].lower(), m[2].lower()) for m in re.findall(r"^\t([A-Z_]+)\s*\(SpellKind\.(\w+),\s*SpellTier\.(\w+)", text, re.M)}


def level(marks, kind):
    """Measured against the middle spell of the same kind, and Mythics against attacks, since they take an attack's place."""
    middle = {}
    for k in ("assault", "ward", "motion"):
        middle[k] = np.median([marks[s][0] for s in marks if kind.get(s, ("", "mythic"))[0] == k and kind[s][1] != "mythic"])
    return {s: marks[s][0] - middle[kind[s][0]] for s in marks if s in kind}


if __name__ == "__main__":
    args = sys.argv[1:]
    before = args[args.index("--against") + 1:] if "--against" in args else []
    after = args[:args.index("--against")] if before else args
    kind = kinds()
    duels = read(after)
    rows, marks = table(duels)
    now = level(marks, kind)
    was = level(table(read(before))[1], kind) if before else {}
    won = [d for d in duels if d[0] != "draw"]
    print(f"{len(duels)} duels, {len(duels) - len(won)} draws, {np.mean([d[1] for d in duels]) / 20:.0f} s on average, middle {np.median([d[1] for d in duels]) / 20:.0f} s")
    print(f"{'spell':18}{'tier':11}{'worth':>7}{'+/-':>5}{'was':>7}{'wins%':>7}{'fights':>8}{'casts':>7}{'dmg/cast':>9}{'dmg/duel':>9}")
    for s in sorted(now, key=lambda s: -now[s]):
        r = rows[s]
        print(f"{s:18}{kind[s][1]:11}{points(now[s]):7.1f}{points(1.96 * marks[s][1]):5.1f}{points(was[s]) if s in was else float('nan'):7.1f}{100 * r['won'] / r['n']:7.1f}{r['n']:8}{r['casts'] / r['n']:7.2f}{r['damage'] / max(1, r['casts']):9.2f}{r['damage'] / r['n']:9.2f}")
    for s in sorted((s for s in marks if s.startswith("school_")), key=lambda s: -marks[s][0]):
        print(f"{s:29}{points(marks[s][0] - np.mean([marks[t][0] for t in marks if t.startswith('school_')])):7.1f}{points(1.96 * marks[s][1]):5.1f}")
    other = {}
    for d in duels:
        for side in d[2]:
            for s, (c, h, dmg) in side[2].items():
                if s not in kind or kind[s][1] == "ultimate":
                    o = other.setdefault(s, [0, 0, 0.0])
                    o[0] += c; o[1] += h; o[2] += dmg
    total = sum(v[2] for d in duels for side in d[2] for v in side[2].values())
    print("everything else, as a share of all damage:", ", ".join(f"{s} {100 * o[2] / total:.1f}%" for s, o in sorted(other.items(), key=lambda e: -e[1][2])[:14]))
