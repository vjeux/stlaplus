---- MODULE OwnStepFirst ----
\* An action leads from a state to itself, and it is the first one that is found. TLC puts the state itself at the end of its set, but it is there already.
EXTENDS Naturals
VARIABLES x, y
Init == x = 0 /\ y = 0
Stay == x = 3 /\ UNCHANGED <<x, y>>
Turn == x < 3 /\ x' = x + 1 /\ y' = y
Back == x = 3 /\ y = 0 /\ x' = 2 /\ y' = 1
Next == Stay \/ Turn \/ Back
Spec == Init /\ [][Next]_<<x, y>> /\ SF_<<x, y>>(Turn)
Ends == <>[](y = 1)
Goes == []<><<Stay>>_<<x, y>> \/ <>(x = 3)
====
