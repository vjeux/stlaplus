---- MODULE AsksInTwoStates ----
\* An argument asks for y in the next state (ENABLED), and the one behind it is y itself. So TLC works y out once more for that one, also if it had its value when Thr was called, and prints again.
EXTENDS Naturals, TLC
VARIABLE n
Say(k, x) == IF PrintT(<<k, x>>) THEN x ELSE x
Kind(x, z) == IF x > 1 THEN z ELSE x
Two(x, z) == z + x
Stay(x) == ENABLED (n' = n + 1 /\ (x)' >= x)
A(y) == Kind(y, 3) + (IF Stay(y) THEN 1 ELSE 0) + Kind(y, y)
B(y) == IF Stay(y) THEN Two(y, y) + Kind(Say("b", y), y) ELSE 0
C(y, w) == Two(Two(y, w), Kind(w, y)) + (IF Stay(w) /\ Stay(y) THEN Kind(w, y) ELSE 1)
D(y) == LET v == Say("d", y) IN Kind(v, 1) + (IF Stay(v) THEN Two(v, v) ELSE 2)
Thr(x, u, z) == IF x > 0 THEN u + z ELSE z
E(y) == y + Thr(1, IF Stay(y) THEN 1 ELSE 2, y)
F(y) == Thr(y + 1, IF Stay(y) THEN 1 ELSE 2, y) + Two(IF Stay(y) THEN y ELSE 0, y)
Init == n = 0
Next == n < 2 /\ n' = n + 1
Inv == PrintT(<<A(Say("A", n)), B(Say("B", n)), C(Say("C", n), Say("D", n + 1)), D(Say("E", n)), E(Say("F", n)), F(Say("G", n))>>)
====
