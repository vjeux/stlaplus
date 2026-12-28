---- MODULE AsksInsideOk ----
\* not through the disk
\* The predicates of the properties miss an answer in the middle, for one state after the other: v is a set of tuples, which is only a number for the code, and what is asked about it has to be worked out by TLC the first time. What the code has worked out for the state before must not stay.
EXTENDS Naturals, FiniteSets
VARIABLES n, v
Some == {{<<i, j>>, <<j, i>>, <<i, i>>} : i \in 0..3, j \in 0..3}
Init == n \in 0..25 /\ v \in Some
Next == n < 30 /\ n' = n + 1 /\ v' \in {v, IF n % 7 = 0 THEN {<<n % 7, n % 5>>} ELSE v, IF n % 5 = 0 THEN v \cup {<<n % 6, 3>>} ELSE v}
Spec == Init /\ [][Next]_<<n, v>> /\ WF_<<n, v>>(Next)
Odd == n % 2 = 1
P == []((Odd /\ <<n % 7, n % 5>> \in v) => <>(n > 20 /\ Cardinality(v) >= 1))
Q == (n % 3 = 0 /\ Cardinality(v) = 2) ~> (n = 30 /\ (<<1, 1>> \in v \/ Cardinality(v) < 90))
====
