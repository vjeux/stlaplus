---- MODULE WithNextState ----
\* The operator of an instance asks for the next state, and is called through a second definition with a variable; also in an instance inside of an instance.
EXTENDS Integers, TLC
VARIABLES x, y, out
J(p) == INSTANCE WithNextStateIn WITH v <- p
O(p) == INSTANCE WithNextStateBetween WITH u <- p
P(p) == INSTANCE WithNextStateBetween WITH u <- p + 1
D(a) == a >= 0 /\ J(a)!Up(0)
W(c) == c > 0 /\ D(x)
E(a) == IF a < 0 THEN 0 ELSE J(a)!Later(1)
V(c) == IF c < 0 THEN 0 ELSE E(x) + E(y) * 10
F(a) == a >= 0 /\ O(0)!Told(a)
G(c) == c > 0 /\ F(x) /\ O(y)!Told(x)
H(a) == IF a < 0 THEN 0 ELSE O(a)!Far(a) + O(a + 1)!Far(1)
I(c) == IF c < 0 THEN 0 ELSE H(x) + H(y) * 10
Init == x = 0 /\ y = 2 /\ out = <<>>
Next == x < 5 /\ x' = x + 1 /\ y' = (y * 3) % 7 /\ out' = <<P(x)!Far(y), W(1), V(1), G(1), I(1), D(y), E(y), F(y), H(y), O(x)!Told(y)>>
====
