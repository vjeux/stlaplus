---- MODULE StepsOfAComponentBad8 ----
\* Three components with three states each, one behind the other. In all of them the states alone say that it could be enough, and only the steps decide. Each property forbids that a step from one of the states comes again and again; a step with y' = 7 leaves the first state of the first component, one with y' = 8 the second one, and one with y' = 9 the third one. So all three of them fail, and whoever leaves out the steps of one state misses that.
EXTENDS Integers
N == 8
VARIABLES x, y
vars == <<x, y>>
Init == x = 0 /\ y = 0
Round(a) == \/ x = a /\ x' = a + 1 /\ y' = (IF a = 0 THEN 7 ELSE 1)
            \/ x = a + 1 /\ x' = a + 2 /\ y' = (IF a = 0 THEN 8 ELSE 2)
            \/ x = a + 2 /\ x' = a /\ y' = (IF a = 0 THEN 9 ELSE 3)
Next == Round(0) \/ Round(10) \/ Round(20) \/ (x \in {2, 12} /\ x' = x + 8 /\ y' = 4)
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
NeverN == ~[]<><<y' = N>>_vars
====
