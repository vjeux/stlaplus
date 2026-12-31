---- MODULE ConditionsOnPartsAtFirst ----
(* The same for the initial states: of 81 functions the conditions leave 9, in the order in which TLC makes them, so the trace begins with the same one. *)
EXTENDS Integers
\* compiler: -Dstla.compile.rounds=1
VARIABLES x, n
Init == n = 0 /\ x \in [{"a", "b", "c", "d"} -> 0..2] /\ x["b"] + n = 1 /\ \A k \in {"c", "d"} : k = "d" => x[k] > 1 - n
Next == n < 2 /\ n' = n + 1 /\ UNCHANGED x
Inv == n = 2 => x["a"] + x["c"] < 3
====
