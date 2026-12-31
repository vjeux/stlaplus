---- MODULE ByChanceThroughAConstant ----
\* The same with a number by chance: p is another number each time that Same asks for it, so the two are different sooner or later.
EXTENDS Integers, TLC
CONSTANT L
VARIABLES n
OpL == RandomElement(1..1000000)
Same(p) == p = p + 0 * n
Init == n = 0
Next == n < 50 /\ n' = n + 1
Never == [][Same(L)']_n
====
