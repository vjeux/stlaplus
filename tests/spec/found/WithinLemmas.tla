---- MODULE WithinLemmas ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT K
D(k) == IF k > 0 /\ k < 9 THEN <<k, K, {i \in 1..6 : i # k /\ i # K}>> ELSE <<>>
E(k) == IF k > 0 /\ k < 9 THEN <<D(k), D(k), K>> ELSE <<>>
LEMMA Same == \A j \in 1..3, i \in 1..3 : E(j) = E(j)
THEOREM Text == ToString({<<E(j), E(j)>> : j \in 1..3, i \in 1..3}) # ""
THEOREM Small == \A j \in 1..3, i \in 1..3 : PrintT(<<"small", K, E(j)>>)
====
