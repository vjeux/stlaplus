---- MODULE PlaceOfAFilter ----
\* options: -terse
\* With -terse, TLC does not list a filter that stands in a state: it writes where the condition is in the specification. Here the same set is made at two places, by Init and by Next. Equal values had one number in the code, with the text of the first one, so the states of Next said that their filter is in Init.
EXTENDS Integers, TLC
VARIABLES n, s
Init == n = 0 /\ s = {y \in {1, 2} \X {3, 4} : y[2] # n}
Next == n < 30 /\ n' = n + 1 /\ s' = {y \in {1, 2} \X {3, 4} : y[2] # n}
Inv == n % 10 # 1 \/ PrintT(s)
====
