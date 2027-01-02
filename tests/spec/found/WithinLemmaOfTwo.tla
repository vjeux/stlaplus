---- MODULE WithinLemmaOfTwo ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS K, Q
D(k) == IF k > 0 /\ k < 9 THEN <<k, K, Q, {i \in 1..6 : i # k /\ i # K /\ i # Q}>> ELSE <<>>
E(k) == IF k > 0 /\ k < 9 THEN <<D(k), D(k), K>> ELSE <<>>
LEMMA Same == \A j \in 1..3, i \in 1..3 : E(j) = E(j)
THEOREM Small == \A j \in 1..2, i \in 1..3 : PrintT(<<"two", K, Q, E(j)>>)
====
