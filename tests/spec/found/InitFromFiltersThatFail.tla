---- MODULE InitFromFiltersThatFail ----
\* The outer condition comes to a member for which it fails, but only after 40 initial states. TLC says which one it was.
\* compiler: -Dstla.compile.first=0 -Dstla.compile.start=1
EXTENDS Integers
VARIABLES n, a
K == {f \in [1..4 -> 0..4] : f[2] < 3}
L == {g \in K : g[1] # 1}
Init == n = 0 /\ a \in {h \in L : h[1] < 2 \/ 12 \div h[2] > 3 + h[4]}
Next == n < 2 /\ n' = n + 1 /\ a' = a
====
