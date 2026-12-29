---- MODULE LevelInGroup ----
(* The actions of the members of a set have one code, with the member and the level behind the words of the state. *)
EXTENDS Naturals, TLC
CONSTANT S
VARIABLES f, n
Init == f = [s \in S |-> 0] /\ n = 0
Next == \E s \in S : /\ (f[s] < 2 /\ (n + TLCGet("level")) % 3 # 2) \/ f[s] = 0
                     /\ f' = [f EXCEPT ![s] = @ + 1]
                     /\ n' = (n + TLCGet("level")) % 4
Inv == n < 4 /\ TLCGet("level") < 14
====
