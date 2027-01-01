---- MODULE AnswerWithAPartThatGetsSorted ----
\* D makes a new record with a new set in it: whoever sorts the set doesn't sort the next one.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == LET k == p IN [a |-> {3, k + 0, 1 * 1}, b |-> 2]
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E r \in {D(2)} : \E s \in {IF n < 4 THEN r.a = {1, 2, 3} ELSE FALSE} : out' = <<s, IF n = 5 THEN <<"a" \in r.a>> ELSE <<>>>>
====
