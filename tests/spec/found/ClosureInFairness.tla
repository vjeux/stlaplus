---- MODULE ClosureInFairness ----
\* An operator that uses itself in ENABLED, where it reads only the present state: the fairness asks for that in each state.
EXTENDS Integers
VARIABLES e, n
N == 1..3
RECURSIVE Closed(_)
Closed(S) == LET T == S \cup {<<x, y>> \in N \X N : \E z \in N : <<x, z>> \in S /\ <<z, y>> \in S} IN IF T \subseteq S THEN S ELSE Closed(T)
Cycle == \E t \in N : <<t, t>> \in Closed({p \in N \X N : p \in e})
Init == e = {} /\ n = 0
Add == n < 3 /\ n' = n + 1 /\ \E p \in {<<1, 2>>, <<2, 3>>, <<3, 1>>} : e' = e \cup {p}
Clear == Cycle /\ e' = {} /\ n' = 0
Next == Add \/ Clear
Prop == WF_<<e, n>>(Clear) => []<>(n < 3)
====
