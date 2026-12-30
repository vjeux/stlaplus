---- MODULE DeadlocksBesideAViolation ----
\* Good is violated on one way, and there is a deadlock on another one three steps later. TLC prints the violation, goes on, and prints the deadlock; until that is out, all other workers come to the end of their ways, which is one more deadlock for each of them.
\* workers: 4 8
EXTENDS Integers
VARIABLES x, w
Init == x = 0 /\ w \in 1..20
Next == x < 55 /\ x' = x + 1 /\ w' = w /\ ~(x = 25 /\ w = 18)
Good == ~(x = 22 /\ w = 16)
====
