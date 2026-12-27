---- MODULE LooksInDomain ----
(* TLC sorts the domain when it makes the function, and fails: it can not compare a tuple with a function that has a model value among its arguments. To look for v in K itself, it does not sort. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS B_2, j, B_1, T_a, k, T_b, m2
VARIABLES n, v
K == {<<1, 2>>, [z \in {m2, 2} |-> 1], [z \in 0..1 |-> 1]}
T == <<K, K>>
Init == n = 0 /\ v = [z \in {1, 2} |-> z]
Next == n < 14 /\ n' = n + 1 /\ v' = v
Inv == n # 8 \/ (v \in DOMAIN [zq \in T[1] |-> 1]) \/ TRUE
====
