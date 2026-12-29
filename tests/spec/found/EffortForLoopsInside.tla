---- MODULE EffortForLoopsInside ----
\* Four names go through all subsets of a set, and in the third way each of them gets a loop in place of its copies. When there was no room left, each loop still began, tried its copies and gave them up, for all members of all names: 17 million expressions, where 400,000 are the limit.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets, Sequences
VARIABLES v, s
Init == v = 0 /\ s = {1, 3}
Next == v < 7 /\ v' = v + 1 /\ s' = s \cup {v % 5}
Inv == v < 7 \/ (\E a, b, c, d, e, g, h, i, j, k, l, m \in (s \X s) : a[2] + b[2] + c[2] + d[2] + e[2] + g[2] + h[2] + i[2] + j[2] + k[2] + l[2] + m[2] + v > 0) \/ v > 6
====
