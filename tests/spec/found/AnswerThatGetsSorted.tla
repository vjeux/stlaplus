---- MODULE AnswerThatGetsSorted ----
\* D makes a new set each time, as it is written: whoever sorts it doesn't sort the next one. "a" \in s compares with the first member of a set that isn't sorted, and else by halves.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
R == [a |-> 1, b |-> 2, c |-> 3]
D(p) == LET k == p IN {3, k + 0, 1 * 1}
Init == n = 0 /\ out = <<>>
Next == /\ n < 6 /\ n' = n + 1
        /\ \E r \in {D(2)} : \E s \in {IF n < 4 THEN r = {1, 2, 3} ELSE FALSE} : out' = <<s, IF n = 5 THEN <<"a" \in r>> ELSE <<>>>>
====
