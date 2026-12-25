---- MODULE PrintInActionConstraint ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
Init == n = 0 /\ x = [a |-> 1, b |-> 0]
Next == n < 20 /\ n' = n + 1 /\ x' = [b |-> n, a |-> 1]
ACon == n % 6 # 0 \/ PrintT(ToString(x'))
====
