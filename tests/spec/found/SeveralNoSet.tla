---- MODULE SeveralNoSet ----
\* The second of three sets can't be listed. TLC has worked out the first one, and not the third.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(k) == \A i \in P("S", {1}), j \in P("T", 7), l \in P("U", {1}) : TRUE
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x)>>
====
