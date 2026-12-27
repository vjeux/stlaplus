---- MODULE DomainFirst ----
(* To look for a function in [S -> T], TLC compares the domains first, and looks at the values only if they are the same. The evaluator for the test had looked at the values. *)
\* compiler: -Dstla.compile.after=5 -Dstla.compile.machine=2
EXTENDS Integers, FiniteSets
VARIABLES n, o
K == [{1} -> (SUBSET {1, 2}) \cup (SUBSET {2, 3})]
Init == n = 0 /\ o = TRUE
Next == n < 60 /\ n' = n + 1 /\ o' = IF n % 10 = 9 THEN [x \in 1..2 |-> "a"] \in K ELSE TRUE
====
