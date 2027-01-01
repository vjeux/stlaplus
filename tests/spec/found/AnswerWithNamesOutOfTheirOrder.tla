---- MODULE AnswerWithNamesOutOfTheirOrder ----
\* D makes a record whose names stand in another order. Whoever sorts it moves them, but not those of the next one.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == LET k == p IN [c |-> k * 1, a |-> k + 0, b |-> 1]
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E r \in {D(1)} : \E s \in {IF n < 4 THEN r = R ELSE FALSE} : out' = <<s, IF n = 5 THEN <<3 \in DOMAIN r>> ELSE <<>>>>
====
