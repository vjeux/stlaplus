---- MODULE PickedOneThatFails ----
\* The condition fails for a member, and TLC says for which one.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
S(n) == {f \in [0..1 -> 0..3] : \A k \in 5..6 : k \div f[n] > 2}
Init == x = 0 /\ out = 0
Next == x < 3 /\ x' = x + 1 /\ out' = <<[i \in 0..1 |-> i] \in S(1), [i \in 0..1 |-> 9] \in S(0), IF x = 1 THEN [i \in 0..1 |-> i] \in S(0) ELSE FALSE>>
====
