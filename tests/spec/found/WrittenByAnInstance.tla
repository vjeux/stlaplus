---- MODULE WrittenByAnInstance ----
\* What an instance puts in the place of a constant is worked out where the instance uses it: here in a function that TLC keeps as it was written, because the view leaves the variable out. So each look at x gives another value, and the action is possible in another step each time.
EXTENDS Integers, TLC
VARIABLES n, x
Ins == INSTANCE WrittenByAnInstanceInst WITH a <- (IF TLCSet(1, TLCGet(1) + 1) THEN TLCGet(1) % 5 ELSE 0)
Init == n = 0 /\ TLCSet(1, 0) /\ x = Ins!F
Next == n' = (n + 1) % 7 /\ x' = x
Spec == Init /\ [][Next]_<<n, x>> /\ SF_n(Next /\ x[{1}] > 1)
Pr == []<>(n = 5)
Vw == n
====
