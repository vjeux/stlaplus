---- MODULE CountsAgainAfterEnabled ----
\* As PrintsAgainAfterEnabled, with a number in place of the text: whoever works W out less often than TLC finds no violated invariant.
EXTENDS Integers, TLC
VARIABLE n
W(e) == IF TLCSet(1, TLCGet(1) + 1) THEN e ELSE e
D1(y, z) == z /\ y >= 0
D2(x) == x = x /\ (\E k9 \in {0, 1} : D1(x + k9, (ENABLED (n' = n + 1 /\ ((x + k9))' = (x + k9)))))
D3(y) == D2(W(y))
Init == n = 0 /\ TLCSet(1, 0)
Next == n < 3 /\ n' = n + 1
Inv == (D3(7) \/ TRUE) /\ TLCGet(1) < 15
====
