---- MODULE WrittenFilterInAStateAsked ----
\* As WrittenFilterInAState: whoever looks for something in x asks the filter inside of it, and that draws. The fairness only reads the variable x, so nothing in it shows that.
EXTENDS Integers, TLC
VARIABLES n, x
Init == n = 0 /\ x = [{1} -> {s \in SUBSET (1..3) : RandomElement(1..5) > 2}]
Next == n' = (n + 1) % 7 /\ x' = x
Spec == Init /\ [][Next]_<<n, x>> /\ SF_n(Next /\ [j \in {1} |-> {1}] \in x)
Pr == []<>(n = 5)
====
