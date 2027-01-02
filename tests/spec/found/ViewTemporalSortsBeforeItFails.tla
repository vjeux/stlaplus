---- MODULE ViewTemporalSortsBeforeItFails ----
EXTENDS Integers, TLC
\* In each state TLC asks the temporal formula about all next states, and sorts them for that. Then it fails in the state behind, and the text shows a sorted record. The states that are made again for the error need the same questions (Live.asks).
Names == [a |-> 0, b |-> 0]
VARIABLES n, v
Init == n = 0 /\ v = ([b |-> 0, a |-> 1] :> 7)
Next == n < 500 /\ n' = n + 1 /\ v' = ([b |-> n, a |-> 1] :> 7)
Look == n
Live == []<>(n < 450 \/ (v @@ (1 :> 0)) = (1 :> 0))
Spec == Init /\ [][Next]_<<n, v>> /\ WF_n(Next)
====
