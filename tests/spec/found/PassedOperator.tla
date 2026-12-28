---- MODULE PassedOperator ----
\* compiler: -Dstla.compile.way=2
\* An operator that is passed on looks at its argument where it is used. So ENABLED can ask for Apply(Up, x), where nothing is known of the next state.
EXTENDS Integers, FiniteSets, TLC
VARIABLES x, y
vars == <<x, y>>
Apply(F(_), v) == F(v)
RECURSIVE Sum(_)
Sum(S) == IF S = {} THEN 0 ELSE LET m == CHOOSE m \in S : \A n \in S : m <= n IN m + Sum(S \ {m})
Up(v) == IF Sum({i \in 0..v : i % 3 = 1}) % 4 = 3 THEN {} ELSE {(Sum(0..v) + 1) % 11, v + 1}
Tick == x < 20 /\ x' \in Apply(Up, x) /\ y' = x
Init == x = 0 /\ y = 0
Next == Tick \/ (x' = (x + 1) % 21 /\ y' = 0)
Spec == Init /\ [][Next]_vars /\ WF_vars(Tick)
Prop == []<>(y = 0 \/ x > 3)
Look == PrintT(<<x, y, ENABLED Tick>>)
====
