---- MODULE NamesInBothStates ----
\* compiler: -Dstla.compile.way=2
\* `a` has a value in this state already when the last expression is asked for, and `d` gets it through `b`. But b' needs the one that `a` has in the next state: so `b` stands twice in the question.
EXTENDS Integers, TLC
VARIABLES x, y
vars == <<x, y>>
Largest(S) == CHOOSE m \in S : \A n \in S : m >= n
Step == LET a == x * x + 1  b == Largest({a + 1, x})  d == Largest({b + 3, x}) IN a > 0 /\ y' = Largest({d, b'})
Next == x < 9 /\ x' = x + 1 /\ Step
Init == x = 0 /\ y = 0
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == <>(x = 9)
Look == PrintT(<<x, y>>)
====
