---- MODULE EdgeReads ----
EXTENDS Integers, Sequences, FiniteSets, TLC
\* Values of one variable that TLC reads as sequences, functions and sets although they are written in other ways. The analysis finds no form for v, so the code reads the values itself. No state may go to TLC.
VARIABLES n, v, r
F(k) == [i \in 1..k |-> i * k]
G(k) == [i \in 0..k |-> i + k]
H(k) == [i \in {1, 2} |-> <<i, k>>]
All(k) == CASE k % 12 = 0 -> <<k, k + 1>> [] k % 12 = 1 -> F(k % 5) [] k % 12 = 2 -> [a |-> k, b |-> <<k>>] [] k % 12 = 3 -> G(k % 4) [] k % 12 = 4 -> H(k) [] k % 12 = 5 -> <<>> [] k % 12 = 6 -> [x \in {} |-> x]
          [] k % 12 = 7 -> [s \in {"a", "b", "c"} |-> k] [] k % 12 = 8 -> (1 :> k @@ 2 :> 5) [] k % 12 = 9 -> <<<<k>>, F(3)>> [] k % 12 = 10 -> [x \in {{1}, {2, 3}} |-> Cardinality(x)] [] OTHER -> SubSeq(<<k, 2, 3>>, 2, 3)
Kind(k) == k % 12
Seqs == {0, 1, 4, 5, 6, 8, 9, 11}
Read(k, w) == IF Kind(k) \in Seqs THEN <<Len(w), IF Len(w) > 0 THEN Head(w) ELSE 0, Tail(IF Len(w) > 0 THEN w ELSE <<1>>)>> ELSE <<Cardinality(DOMAIN w), 0, 0>>
More(k, w) == CASE Kind(k) \in Seqs /\ Kind(k) # 6 /\ Len(w) > 1 -> <<w[1], w[2], w[Len(w)]>> [] Kind(k) \in {2, 7} -> <<w.a, w["b"], DOMAIN w>> [] Kind(k) = 3 -> <<w[0], w[k % 4], DOMAIN w>> [] Kind(k) = 10 -> <<w[{1}], w[{2, 3}], DOMAIN w>> [] OTHER -> <<w, DOMAIN w, 0>>
Init == n = 0 /\ v = All(0) /\ r = <<0, 0>>
Next == n < 600 /\ n' = n + 1 /\ v' = All(n + 1) /\ r' = <<Read(n, v), More(n, v)>>
Inv == Cardinality(DOMAIN v) >= 0 /\ (Kind(n) \in Seqs => Len(v) = Cardinality(DOMAIN v))
====
