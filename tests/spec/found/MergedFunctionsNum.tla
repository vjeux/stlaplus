---- MODULE MergedFunctionsNum ----
\* f @@ g and x :> y for each pair of some functions, one after the other: the function that comes out has another form for each of them.
EXTENDS Naturals, Sequences, FiniteSets, TLC
CONSTANTS m1, m2
VARIABLES f, g, h, n
M == 14
F(q_) == CASE q_ = 1 -> <<>> [] q_ = 2 -> <<7>> [] q_ = 3 -> <<7, 8>> [] q_ = 4 -> [i \in 1..2 |-> i] [] q_ = 5 -> [i \in 0..1 |-> i] [] q_ = 6 -> [i \in 2..3 |-> i + 5] [] q_ = 7 -> [i \in {} |-> 1] [] q_ = 8 -> [i \in 1..0 |-> 1] [] q_ = 9 -> (1 :> 7) [] q_ = 10 -> (3 :> 7) [] q_ = 11 -> [i \in {2, 5} |-> i] [] q_ = 12 -> [i \in 3..4 |-> <<>>] [] q_ = 13 -> (2 :> 9) [] q_ = 14 -> [i \in {1} |-> {}]
Init == f = <<>> /\ g = {} /\ h = 0 /\ n = 0
Take == /\ n % 4 = 0 /\ n \div 4 < M * M /\ n' = n + 1 /\ h' = h
        /\ f' = F(1 + ((n \div 4) \div M)) /\ g' = F(1 + ((n \div 4) % M))
Put == n % 4 = 1 /\ n' = n + 1 /\ h' = f @@ g /\ UNCHANGED <<f, g>>
Two == n % 4 = 2 /\ n' = n + 1 /\ h' = <<DOMAIN h, h, Cardinality(DOMAIN h), f :> g>> /\ f' = h @@ (g @@ f) /\ g' = h
One == n % 4 = 3 /\ n' = n + 1 /\ h' = {f} /\ f' = (g :> h) /\ g' = <<g, f>>
Next == Take \/ Put \/ Two \/ One
Inv == n < 4 * M * M
====
