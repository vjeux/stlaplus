---- MODULE BagOfMixedRecords ----
\* A bag of messages that are records with different fields, as many specifications have it: @@ has to find the place of each new one between them.
EXTENDS Naturals, FiniteSets, TLC
CONSTANTS N, r1, r2
VARIABLES msgs, log, n
Rep == {r1, r2}
A(r, k) == [type |-> "A", from |-> r, view |-> k]
B(r, k) == [type |-> "B", from |-> r, view |-> k, log |-> <<k>>]
C(r) == [type |-> "C", to |-> r]
Send(m, b) == IF m \in DOMAIN b THEN [b EXCEPT ![m] = @ + 1] ELSE b @@ (m :> 1)
Cast(s, b) == LET new == s \ DOMAIN b IN [m \in DOMAIN b |-> IF m \in s THEN b[m] + 1 ELSE b[m]] @@ [m \in new |-> 1]
Init == msgs = <<>> /\ log = [r \in Rep |-> 0] /\ n = 0
Up(r) == log[r] < N /\ log' = [log EXCEPT ![r] = @ + 1] /\ msgs' = Cast({A(q, log[r]) : q \in Rep \ {r}} \cup {C(r)}, msgs) /\ n' = n
Answer(m) == msgs[m] > 0 /\ m.type = "A" /\ msgs' = Send(B(m.from, m.view), [msgs EXCEPT ![m] = @ - 1]) /\ UNCHANGED <<log, n>>
Drop(m) == msgs[m] > 0 /\ m.type # "A" /\ msgs' = [msgs EXCEPT ![m] = @ - 1] /\ n' = (n + 1) % 3 /\ UNCHANGED log
Next == (\E r \in Rep : Up(r)) \/ (\E m \in DOMAIN msgs : Answer(m) \/ Drop(m))
Inv == Cardinality(DOMAIN msgs) <= 4 * N + 2 /\ \A m \in DOMAIN msgs : msgs[m] <= 2 * N
====
