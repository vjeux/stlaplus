---- MODULE PassedPrime ----
\* compiler: -Dstla.compile.way=2
\* One of the operators that are passed on looks at the next state. `a` has a value in this state already when it is asked for, and another one there.
EXTENDS Integers, TLC
VARIABLES x, y
vars == <<x, y>>
Apply(F(_), v) == F(v)
Least(S) == CHOOSE m \in S : \A n \in S : m <= n
After(v) == Least({v', 40})
Same(v) == Least({v, 40})
Tick == x < 9 /\ x' = x + 1 /\ LET a == x * 2 + 1 IN a < 30 /\ y' = Apply(After, a)
Init == x = 0 /\ y = 0
Next == Tick \/ (x' = 0 /\ y' = Apply(Same, 0))
Spec == Init /\ [][Next]_vars /\ WF_vars(Tick)
Prop == []<>(x = 0 \/ x > 3)
Look == PrintT(<<x, y, ENABLED Tick>>)
====
