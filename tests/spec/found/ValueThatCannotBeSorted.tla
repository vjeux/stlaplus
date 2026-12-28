---- MODULE ValueThatCannotBeSorted ----
\* An action that goes on to no next state never looks at the value that it gives s: a set that can't be sorted. <<Next>>_vars compares it with s', and that sorts it.
EXTENDS Integers
VARIABLES s, n
vars == <<s, n>>
Init == s = {1} /\ n = 0
Odd == n = 4 /\ s' = {1} \cup {IF n > 3 THEN "a" ELSE 2} /\ n' = n + 1 /\ n > 5
Step == n < 9 /\ n' = n + 1 /\ s' = {n}
Next == Odd \/ Step
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == <>(n = 9)
====
