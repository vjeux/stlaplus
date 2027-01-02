---- MODULE PartThatReadsSomethingElseToo ----
\* The loop reads places of r.q, and all of r.p and of m, because it asks for the length of the one and for the value of the other. Each step changes one of the three.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, r, out
Ask(x, m) == {i \in 1..100 : x.q[i] = Len(x.p) \/ x.q[i] = m}
Init == n = 0 /\ r = [p |-> <<1, 2>>, q |-> [i \in 1..100 |-> i % 9]] /\ out = <<>>
Next == n < 40 /\ n' = n + 1 /\ r' = (IF n % 9 = 0 THEN [r EXCEPT !.p = Append(@, 5)] ELSE [r EXCEPT !.q[n + 40] = Len(r.p)]) /\ out' = <<Ask(r, 5), Ask(r, n \div 7)>>
====
