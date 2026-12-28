---- MODULE PassedInConstant ----
\* compiler: -Dstla.compile.way=2
\* The same with a constant operator that the configuration replaces by one that looks at the next state.
EXTENDS Integers, TLC
CONSTANT Op(_)
VARIABLES x, y
vars == <<x, y>>
Apply(F(_), v) == F(v)
Least(S) == CHOOSE m \in S : \A n \in S : m <= n
After(v) == Least({v', 40})
Tick == x < 9 /\ x' = x + 1 /\ LET a == x * 2 + 1 IN a < 30 /\ y' = Apply(Op, a) + Op(a)
Init == x = 0 /\ y = 0
Next == Tick \/ (x = 9 /\ x' = 0 /\ y' = 1)
Spec == Init /\ [][Next]_vars /\ WF_vars(Tick)
Prop == []<>(x = 0 \/ x > 3)
Look == PrintT(<<x, y, ENABLED Tick>>)
====
