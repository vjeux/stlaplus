---- MODULE ViewPrintsLive ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, b
Init == n = 0 /\ b = 0
Next == n' = (n + 1) % 4 /\ b' = n % 2 /\ PrintT(<<"act", n>>)
X == <<n, b, PrintT(<<"view", n>>)>>
Spec == Init /\ [][Next]_<<n, b>> /\ WF_<<n, b>>(Next)
L == []<>(n = 1)
====
