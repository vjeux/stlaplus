---- MODULE KeptName06 ----
(* In front of the last variable that gets a value, TLC works out a name of a LET at each place again, and the argument of an operator again after another variable has got its value. So an error in a value that was not needed before comes there. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, o
F == [a \in 1..2 |-> 6 \div (IF a = 2 THEN 6 - n ELSE 1)]
Op(g) == \E x \in {1, 2} : o' = x /\ (IF x = 1 THEN g[1] = 6 ELSE DOMAIN g = {1, 2})
Init == n = 0 /\ o = 0
Next == n < 12 /\ n' = n + 1 /\ Op([a \in 1..2 |-> 6 \div (IF a = 2 THEN 6 - n ELSE 1)])
Inv == TRUE
====
