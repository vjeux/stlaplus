---- MODULE PrintAsMadeWithin ----
\* As PrintAsMade, with a constraint for steps: some next states are outside of it, and stand in front of others in the list that the code makes. They are not in the behavior graph.
EXTENDS Integers, Sequences, TLC
VARIABLES n, k, s
vars == <<n, k, s>>
Init == n = 0 /\ k = 0 /\ s = {0}
Next == /\ n' = (n + 1) % 6
        /\ \/ k' = 1 - k /\ s' = {0}
           \/ k' = k /\ s' = {x \in 0..3 : x < 1}
           \/ k' = 0 /\ s' = 0..0 /\ n # 2
           \/ k' = 1 /\ s' = {x - x : x \in 1..2} /\ n \in {1, 4}
Within == n' # 3 \/ k' = k
Step == PrintT(<<"step", n', k', s'>>) /\ n' = 1
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Often == []<><<Step>>_vars
Inv == n < 7
====
