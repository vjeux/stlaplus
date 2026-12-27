---- MODULE FairKindsFails ----
\* Weak and strong fairness of many actions, and properties that hold and that don't: the possible error models of TLC are put together again, and must give the same answer.
EXTENDS Naturals
CONSTANTS N, W
VARIABLES x, on, last
vars == <<x, on, last>>
I == 1..N
Init == x = 0 /\ on = {} /\ last = 0
Up(i) == i \notin on /\ on' = on \cup {i} /\ last' = i /\ UNCHANGED x
Down(i) == i \in on /\ on' = on \ {i} /\ last' = 0 /\ x' = (x + i) % 3
Next == \E i \in I : Up(i) \/ Down(i)
Spec == Init /\ [][Next]_vars /\ (\A i \in I : SF_vars(Down(i))) /\ (\A i \in 1..W : WF_vars(Up(i)))
Holds == \A i \in 1..W : (i \notin on) ~> (i \in on)
Fails == []<>(x = 0)
====
