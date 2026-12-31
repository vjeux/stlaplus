---- MODULE GrowsTwice ----
(* Nobody says how long q can get, so the analysis guesses 4 elements, and as many sets for w. When a value has no place, all states are written again and all code is made again. So a sequence gets room for twice as many two times, and after that it becomes
   the number of its value: once for each new length would be thirty times here. *)
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, k, q, w
\* form of q: sequence of 4 x 0..3
Init == n = 0 /\ k = 0 /\ q = <<>> /\ w = {}
Next == /\ n < 30 /\ n' = n + 1 /\ k' \in 0..9
        /\ q' = Append(q, k % 4) /\ w' = w \cup {{n % 5, (n + k) % 7}}
View == <<n, k>>
Inv == Len(q) = n /\ Cardinality(w) <= n
====
