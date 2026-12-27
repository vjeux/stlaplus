---- MODULE EndlessForWorkers ----
(* With several workers, somebody looks at the constants before the search begins: can TLC list one of them for all workers? To see whether the members come in order it went through R, and that fails, because Seq({}) has no list. Nobody caught that, and the run was at its end. *)
\* workers: 4
EXTENDS Integers, Sequences
VARIABLES n, o
R == [w : {1}] \cup [q : Seq({})]
Init == n = 0 /\ o = {}
Next == n < 60 /\ n' = n + 1 /\ o' = IF n > 70 THEN {R # {n}} ELSE {[w |-> 1] \in R}
====
