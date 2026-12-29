---- MODULE TheoremsInEnabled ----
\* What stands in place of v asks for p in the next state, inside of ENABLED, and only the name of a theorem uses it. So whoever calls C has to hand on what p stands for, and not the value that it has now.
EXTENDS Integers, TLC
VARIABLES x, y, out
E(p) == INSTANCE TheoremsOfAnInstanceIn WITH k <- 1, v <- (IF ENABLED (x' = 1 /\ y' = 0 /\ out' = 0 /\ p' = 1) THEN 1 ELSE 9)
C(a) == a >= 0 /\ E(a)!Low
W(c) == c > 0 /\ C(x)
F(a) == IF a < 0 THEN 0 ELSE (IF E(a)!Low THEN 1 ELSE 2) + (IF E(a)!Asks(a) THEN 10 ELSE 20)
G(c) == IF c < 0 THEN 0 ELSE F(x) + F(y) * 100
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (y + 1) % 2 /\ out' = <<W(1), C(x), F(x), G(1), G(2)>>
====
