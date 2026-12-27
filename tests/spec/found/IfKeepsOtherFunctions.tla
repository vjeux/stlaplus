---- MODULE IfKeepsOtherFunctions ----
\* The ways through an IF and a CASE give functions of several arguments, functions with an empty domain or with one that TLC has no list for, and functions of a variable.
EXTENDS Naturals, Sequences, FiniteSets
VARIABLES f, g, s, n
D == {1, 2}
Init == f = [i \in D |-> i] /\ g = [p \in D \X D |-> p[1]] /\ s = {} /\ n = 0
Two(k) == IF k = 0 THEN [v |-> g] ELSE [v |-> [i \in D, j \in D |-> i + j * k]]
None(k) == IF k = 0 THEN [v |-> f] ELSE [v |-> [i \in s |-> k]]
Many(k) == CASE k = 0 -> [v |-> f] [] k = 1 -> [v |-> [i \in D \cup s |-> k + i]] [] OTHER -> [v |-> [i \in D |-> f[i] * k % 5]]
A(k) == LET t == Two(k) IN n' = (n + t.v[<<1, 2>>]) % 7 /\ g' = [g EXCEPT ![<<1, 1>>] = t.v[<<2, 1>>] % 3] /\ UNCHANGED <<f, s>>
B(k) == LET t == None(k) IN DOMAIN t.v # {} /\ s' = (DOMAIN t.v) \cup {(k + n) % 3} /\ n' = Len(IF t.v = <<>> THEN <<1>> ELSE <<1, 2>>) /\ UNCHANGED <<f, g>>
C(k) == LET t == Many(k) IN t.v[1] < 5 /\ f' = [i \in D |-> t.v[i]] /\ n' = Cardinality({i \in D : t.v[i] > 1}) /\ UNCHANGED <<g, s>>
Next == \E k \in 0..2 : A(k) \/ B(k) \/ C(k)
Inv == n < 9 /\ Cardinality(s) < 5
====
