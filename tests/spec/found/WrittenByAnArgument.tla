---- MODULE WrittenByAnArgument ----
\* As WrittenFunctionBesideAView, but nothing in the brackets says that they draw: B is an operator that somebody passes on, and F(t) calls it in there.
EXTENDS Integers, TLC
VARIABLES n, x
Above(F(_)) == {t \in SUBSET (1..3) : F(t) > 2}
B(t) == RandomElement(1..5)
Init == n = 0 /\ x = Above(B)
Next == n' = (n + 1) % 7 /\ x' = x
Spec == Init /\ [][Next]_<<n, x>> /\ WF_n(Next)
Pr == []<>({1} \in x)
Vw == n
====
