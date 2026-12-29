---- MODULE WithInEnabled ----
\* What stands in place of v asks for p in the next state, inside of ENABLED. So it needs what p stands for, and not the value that p has now.
EXTENDS Integers, TLC
VARIABLES x, y, out
J(p) == INSTANCE WithInEnabledIn WITH v <- (IF ENABLED (x' = 1 /\ y' = 0 /\ out' = 0 /\ p' = 1) THEN 10 ELSE 20)
D(a) == a >= 0 /\ J(a)!T(1) > 15
E(a) == IF a < 0 THEN 0 ELSE J(a)!U(1)
W(c) == c > 0 /\ D(x)
Q(c) == IF c < 0 THEN 1 ELSE E(x) + E(y)
In(a) == ENABLED (x' = 5 /\ y' = J(a)!T(1) /\ out' = 0 /\ E(x) > 1)
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (y + 1) % 2 /\ out' = <<W(1), D(x), E(x), Q(1), Q(2), In(x), In(y)>>
====
