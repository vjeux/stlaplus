---- MODULE PassedLambdaPrime ----
\* compiler: -Dstla.compile.way=2
\* The same with a LAMBDA, and with one that is passed on by an operator that has got it.
EXTENDS Integers, TLC
VARIABLES x, y
vars == <<x, y>>
Apply(F(_), v) == F(v)
Least(S) == CHOOSE m \in S : \A n \in S : m <= n
Twice(G(_), v) == Apply(G, v) + Apply(LAMBDA w : Least({G(w), 50}), v)
Tick == x < 9 /\ x' = x + 1 /\ LET a == x * 2 + 1 IN a < 30 /\ y' = Twice(LAMBDA w : Least({w', 40}), a)
Init == x = 0 /\ y = 0
Next == Tick \/ (x = 9 /\ x' = 0 /\ y' = Twice(LAMBDA w : w + 1, x))
Spec == Init /\ [][Next]_vars /\ WF_vars(Tick)
Prop == []<>(x = 0 \/ x > 3)
Look == PrintT(<<x, y, ENABLED Tick>>)
====
