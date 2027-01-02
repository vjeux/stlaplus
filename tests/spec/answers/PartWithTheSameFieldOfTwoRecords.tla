---- MODULE PartWithTheSameFieldOfTwoRecords ----
\* All of r.q counts, and of t.q only some places: the same field of two records.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, r, t, out
Ask(a, b) == {i \in 1..96 : b.q[i] = Len(a.q)}
Init == n = 0 /\ r = [q |-> <<1, 2>>, z |-> 0] /\ t = [q |-> [i \in 1..96 |-> i % 6], z |-> 0] /\ out = <<>>
Next == n < 9 /\ n' = n + 1 /\ (IF n % 3 = 0 THEN r' = [r EXCEPT !.q = Append(@, 5)] /\ t' = t ELSE r' = r /\ t' = [t EXCEPT !.q[n + 40] = Len(r.q)]) /\ out' = <<Ask(r, t), Ask([q |-> <<1>>], t)>>
====
