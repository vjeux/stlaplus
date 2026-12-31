---- MODULE OwnUseOfTlcs ----
EXTENDS Integers, OwnUses
\* java: OwnUses
\* The same for a value of TLC's own class `OpRcdValue`, which an operator of the user's returns: there is no class of the user's that extends a value.
VARIABLE n
P(u) == \E x \in {Later(u + 2)} : x + u >= 0
Init == n = 0
Next == n' = (n + 1) % 5
Inv == P(n)
====
