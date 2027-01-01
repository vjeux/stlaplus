---- MODULE HeardInATheoremOfALet ----
\* The instance of the LET has two theorems with a name, and the formula of one of them prints. They aren't definitions of the LET, so only who follows the name finds that. E asks for the other one, and keeps its answers.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == LET I == INSTANCE HeardInLetsTheorem WITH K <- 3 IN IF I!Th THEN Cardinality({i \in 1..5 : i # k}) ELSE 0
E(k) == LET I == INSTANCE HeardInLetsTheorem WITH K <- 3 IN IF I!Fine THEN Cardinality({i \in 1..5 : i # k}) ELSE 0
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<D(1), D(1), D(2), E(1), E(1)>>
====
