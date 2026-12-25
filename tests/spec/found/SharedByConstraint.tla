---- MODULE SharedByConstraint ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
First == [a |-> 0, b |-> 0]
A(r) == \/ n < 30 /\ n' = n + 1 /\ x' = r
        \/ n < 30 /\ n' = n + 1 /\ x' = <<r>>
Init == n = 0 /\ x = 0
Next == A([b |-> n, a |-> 1])
Con == n % 5 # 0 \/ DOMAIN x # {1} \/ PrintT(ToString(x))
====
