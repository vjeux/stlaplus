---- MODULE PrimeInAnInvariant ----
\* x' in an invariant, through a definition: there is no next state.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
A(k) == {k} \subseteq 0..9 /\ <<k, y>> \in (0..9) \X (0..9)
Inv == A(x)
Bad(k) == k < 2 \/ x' > 0
Inv2 == Bad(x)
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<>>
====
