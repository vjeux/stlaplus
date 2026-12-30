---- MODULE WrittenFunctionBesideAView ----
\* The view leaves x out, so TLC never lists the function in it, and works its body out each time that somebody applies it.
EXTENDS Integers, TLC
VARIABLES n, x
Init == n = 0 /\ x = [s \in SUBSET {1, 2} |-> RandomElement(1..5)]
Next == n' = (n + 1) % 7 /\ x' = x
Spec == Init /\ [][Next]_<<n, x>> /\ WF_n(Next)
Pr == []<>(x[{1}] = 4)
Vw == n
====
