---- MODULE LooksFromTheLeftTypesSubset ----
(* The same for SUBSET S and tuples. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS B_2, j, B_1, T_a, k, T_b, m2
VARIABLES n, v

Init == n = 0 /\ v = <<1, T_a>>
Next == n < 14 /\ n' = n + 1 /\ v' = v
Inv == n # 8 \/ ({<<1, T_b>>} \in SUBSET {<<1, k>>, <<1, B_1>>}) \/ TRUE
====
