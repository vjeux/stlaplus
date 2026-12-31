---- MODULE ArgumentsInTheirOrder ----
\* The body asks for b first, then for c, and for a only if both are right. Each of them prints, and TLC keeps what it has for later uses.
EXTENDS Integers, TLC
VARIABLES x, up
Loud(n, v) == PrintT(<<n, v>>) /\ TRUE
Say(n, v) == IF Loud(n, v) THEN v ELSE 0
D(a, b, c) == IF b + c > 3 THEN a + b + c + a ELSE c
E(a, b) == LET q == Say("q", a)  r == Say("r", b)  s == Say("s", q + r) IN IF r > 1 THEN s + r ELSE r
K(a, b) == {a, b, a}
Init == x = 0 /\ up = 0
Next == x < 4 /\ x' = x + 1 /\ up' = D(Say("a", x), Say("b", x + 1), Say("c", 2 * x)) + E(Say("d", x), Say("e", x)) + (IF Say("f", x) \in K(Say("g", 1), Say("h", 2)) THEN 1 ELSE 0)
====
