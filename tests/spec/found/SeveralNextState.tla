---- MODULE SeveralNextState ----
\* Several names whose sets and bodies ask for the next state, and for a name of a LET inside of ENABLED.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(i) == \A j, l \in {i, x'} : (P("j", j) = l) \/ i' = i' \/ x' > j
B(i) == LET z == P("z", i) IN \E k, l \in {z, 7} : k = z' \/ (ENABLED (x' = 9 /\ out' = z)) \/ l > z
C(i) == {j + l + i' : j, l \in {i, 2}}
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x), B(x), C(x)>>
====
