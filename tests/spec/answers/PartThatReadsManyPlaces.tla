---- MODULE PartThatReadsManyPlaces ----
\* A loop reads places that are nearly the same: of two lists, of two fields, and i + 1, i - 1, 2 * i and i + i of one. Each step changes one of them only.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, r, t, out
A(x, y) == {i \in 2..95 : x.p[i] = y.p[i]}
B(x) == {i \in 2..95 : x.p[i] = x.q[i]}
C(x) == {i \in 2..95 : x.p[i] = x.p[i + 1]}
D(x) == {i \in 2..95 : x.p[i + 1] = x.p[i - 1]}
E(x) == {i \in 2..95 : \E j \in 1..1 : LET q == <<i % 3>> IN q[j] = x.p[i]}
F(x) == {i \in 1..65 : x.p[i] # x.p[i + 31] /\ x.p[i] = 1}
Init == n = 0 /\ r = [p |-> [i \in 1..96 |-> i % 4], q |-> [i \in 1..96 |-> i % 3]] /\ t = [p |-> [i \in 1..96 |-> i % 5], q |-> 1] /\ out = <<>>
Next == n < 30 /\ n' = n + 1 /\ (IF n % 3 = 0 THEN r' = [r EXCEPT !.p[n + 40] = 1, !.p[32] = 2 * ((n \div 3) % 2)] /\ t' = t ELSE IF n % 3 = 1 THEN r' = [r EXCEPT !.q[n + 40] = 1] /\ t' = t ELSE r' = r /\ t' = [t EXCEPT !.p[n + 40] = 1]) /\ out' = <<A(r, t), B(r), C(r), D(r), E(r), F(r)>>
====
