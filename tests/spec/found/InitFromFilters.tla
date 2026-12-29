---- MODULE InitFromFilters ----
\* Initial states from a filter over two others. The last condition divides by a number that the first one keeps above 0, so the order of the conditions matters, and so does each of them.
\* compiler: -Dstla.compile.first=0 -Dstla.compile.start=1
EXTENDS Integers
VARIABLES n, a
K == {f \in [1..4 -> 0..4] : f[2] > 0}
L == {g \in K : g[1] + g[3] < 5}
Init == n = 0 /\ a \in {h \in L : 12 \div h[2] > 3 + h[4]}
Next == n < 2 /\ n' = n + 1 /\ a' = a
====
