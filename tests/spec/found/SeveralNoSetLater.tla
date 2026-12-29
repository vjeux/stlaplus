---- MODULE SeveralNoSetLater ----
\* The set for two names is one with values that TLC can't compare.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(k) == \E i \in {1}, j \in {k, "a", <<1>>} : i = j
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x)>>
====
