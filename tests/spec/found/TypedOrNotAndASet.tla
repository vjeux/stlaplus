---- MODULE TypedOrNotAndASet ----
\* y is a model value with a type (A_1) or one without (k). TLC compares the one without with everything, and says no. For the one with a type it ends with an error, also if the other side is a set. The code said no for both, so the search went on.
\* The comparison with {n} only comes in state 7, and there are four more like it: each state asks one of them, and for k none fails.
EXTENDS Integers, FiniteSets
CONSTANTS A_1, k
VARIABLES n, y
Init == n = 0 /\ y = k
Ask(z) == CASE n = 1 -> {n} # z [] n = 2 -> z # {n, 7} [] n = 3 -> <<z>> # <<{n}>> [] n = 4 -> {n} \notin {z} [] n = 5 -> [a |-> z] # [a |-> {n}] [] n = 6 -> ~({n} = z) [] n = 7 -> {n} # z [] OTHER -> TRUE
Next == n < 9 /\ n' = n + 1 /\ y' \in {k, IF n >= 6 THEN A_1 ELSE k} /\ Ask(y)
====
