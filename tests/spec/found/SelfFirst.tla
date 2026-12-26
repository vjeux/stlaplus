---- MODULE SelfFirst ----
(* The analysis before the search looks at an operator that uses itself again and again, until its answer no longer grows. In the first round, first has no value, because Size has none yet. That must not be kept for the next round: else size seems to be
   always 0, and all code is made again when other values come. *)
EXTENDS Integers, FiniteSets
VARIABLES n, seen, size
\* form of size: 0..255
Init == n = 0 /\ seen = {} /\ size = 0
Next == n < 12 /\ n' = n + 1 /\ (\E k \in 1..8 : seen' = seen \cup {k}) /\ size' = LET RECURSIVE Size(_)
                                                                                     first == Size(seen \ 1..8)
                                                                                     Size(s) == IF s = {} THEN 0 ELSE first + Cardinality(s)
                                                                                 IN Size(seen)
====
