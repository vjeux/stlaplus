---- MODULE SharedValue ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
VARIABLE y
Init == n = 0 /\ x = 0 /\ y = 0
Next == n < 20 /\ n' = n + 1 /\ LET r == [b |-> n, a |-> 1] IN \E i \in {1, 2} : x' = r /\ y' = i
Con == n % 5 # 0 \/ PrintT(ToString(x))
====
