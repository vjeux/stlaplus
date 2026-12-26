---- MODULE PairsOfWorkers ----
\* Records in a set that is too large for a bit for each. To make one, the code asks for its values two by two, and holds the numbers of these pairs. If all answers are
\* forgotten in between, because there are too many, the numbers stand for other pairs. Nobody may do that while other workers search.
EXTENDS Naturals
VARIABLES sent, last, n
Init == sent = {} /\ last = 1 /\ n = 0
Next == n < 3 /\ n' = n + 1 /\ \E i \in 1 .. 6, k \in 1 .. 4 : last' = (last * i + k) % 30 /\ sent' = sent \cup {[from |-> i, to |-> last, value |-> <<k, n>>, about |-> last + k]}
Few == \A x \in sent : x.about = x.to + x.value[1] /\ x.value[2] < n
====
