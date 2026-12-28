---- MODULE ClosureOfASet ----
\* A transitive closure: TLC keeps the filter that is passed on as it was written, and lists it only where it needs that. The code has a bit for each pair.
EXTENDS Integers, FiniteSets
VARIABLES e, n
N == 1..3
Support(R) == {r[1] : r \in R} \cup {r[2] : r \in R}
R ** T == LET SR == Support(R) ST == Support(T) IN {<<r, t>> \in SR \X ST : \E s \in SR \cap ST : (<<r, s>> \in R) /\ (<<s, t>> \in T)}
RECURSIVE TC(_)
TC(R) == LET RR == R ** R IN IF RR \subseteq R THEN R ELSE TC(R \cup RR)
Deps == {<<i, j>> \in N \X N : i # j /\ <<i, j>> \in e}
Init == e = {} /\ n = 0
Add == \E p \in N \X N : e' = e \cup {p} /\ n' = Cardinality(TC(Deps))
Stuck == LET all == TC(Deps) stuck == {t \in N : <<t, t>> \in all} IN stuck # {} /\ n' = 100 + Cardinality(stuck) /\ e' = {}
Next == Add \/ Stuck
====
