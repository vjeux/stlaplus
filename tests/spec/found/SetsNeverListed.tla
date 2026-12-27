---- MODULE SetsNeverListed ----
\* compiler: -Dstla.compile.infer=false
(* The initial predicate has two ways, and TLC never goes the first one: that is a set with many more members than there are states. The code listed it, and that took longer than all of TLC. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS N, m1, m2, m3
M == {m1, m2, m3}
RECURSIVE Cnt(_)
Cnt(j) == IF j = 0 THEN 0 ELSE 1 + Cnt(j - 1)
VARIABLES n, x, y
F0 == {q0 \in [1..1 -> (SUBSET (SUBSET {"x", "y", "a"}))] : Cardinality({q0[z0] : z0 \in DOMAIN q0}) # 2}
G0 == {q0 \in F0 : Len(SelectSeq(q0, LAMBDA z212 : Cardinality(z212) \in {1, 2})) < 2}
F1 == {q1 \in [(1..3) -> (BOOLEAN \X BOOLEAN)] : Cardinality({q1[z424] : z424 \in DOMAIN q1}) = 1}
G1 == {q1 \in F1 : \E z434 \in DOMAIN q1 : ~q1[z434][2]}
Init == n = 0 /\ (IF Cardinality(F0) < 8 THEN x \in SUBSET F0 ELSE x \in F0) /\ y \in F1
Next == /\ n < 2 /\ n' = n + 1
        /\ x' \in (IF n = 0 /\ Cardinality(F0) < 9 THEN F0 ELSE {x})
        /\ y' = Cardinality({z444d \in F1 : \A z1081, z1082 \in DOMAIN z444d : z444d[z1081] = z444d[z1082] => z1081 = z1082})
Inv == n < 99
Inv2 == (x \in F0) \/ TRUE
====
