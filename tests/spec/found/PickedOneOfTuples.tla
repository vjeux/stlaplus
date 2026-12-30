---- MODULE PickedOneOfTuples ----
\* The names of a tuple, for a member that has more of them.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
S(n) == {<<p, q>> \in Seq(0..3) : \E k \in 0..n : p + k = q}
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<<<0, 1>> \in S(1), <<2, 1>> \in S(1), IF x = 1 THEN <<1, 2, 3>> \in S(1) ELSE FALSE>>
====
