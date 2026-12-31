---- MODULE OwnUse ----
EXTENDS Integers, OwnUses
\* java: OwnUses
\* The class of the user's extends `OpValue`: TLC asks it where the name x stands. It only came in the middle of this evaluation, and then the object itself was added to a number: an error that TLC doesn't have.
VARIABLE n
P(u) == \E x \in {Later(1 + 0 * u)} : x + u >= 0
Init == n = 0
Next == n' = (n + 1) % 5
Inv == n < 3 \/ P(n)
====
