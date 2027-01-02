---- MODULE PartThatReadsTwoLists ----
\* A loop reads two lists at places that depend on its member, the second one at another place. A step changes the one or the other.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, s, t, out
Same(a, b) == {i \in 1..Len(a) : a[i] = b[(i % 50) + 1]}
Two(r) == {i \in 1..Len(r.p) : r.p[i] = r.q[i]}
Init == n = 0 /\ s = [i \in 1..100 |-> i % 5] /\ t = [i \in 1..100 |-> i % 3] /\ out = <<>>
Next == n < 9 /\ n' = n + 1 /\ (IF n % 2 = 0 THEN s' = [s EXCEPT ![n + 40] = 2] /\ t' = t ELSE s' = s /\ t' = [t EXCEPT ![n + 40] = 2]) /\ out' = <<Same(s, t), Two([p |-> s, q |-> t])>>
====
