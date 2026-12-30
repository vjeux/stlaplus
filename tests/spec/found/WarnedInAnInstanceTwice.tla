---- MODULE WarnedInAnInstanceTwice ----
\* The same with a second warning, for which the evaluator did stop. Then TLC did the state itself, and the first warning came for the second time before the other one, and not after it.
\* warnings
EXTENDS Integers
VARIABLES v, w, n, out
J == INSTANCE WarnedInAnInstanceInst WITH v <- w, w <- v
Init == v \in 0..2 /\ w \in 0..2 /\ n = 0 /\ out = <<>>
Next == n < 40 /\ n' = n + 1 /\ v' = (v + 1) % 3 /\ w' = (w + v) % 3 /\ out' = IF n < 30 THEN <<>> ELSE <<J!One(1, 2), J!Two(0, 2)>>
====
