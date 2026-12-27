---- MODULE IfKeepsAFunction ----
\* A model of my own: one operator gives a record with a function of a variable or with a new function, and another operator goes on with it.
EXTENDS Naturals, FiniteSets
CONSTANTS Max
VARIABLES e, idx, sum
P == {"p1", "p2", "p3"}
T == {"t1", "t2"}
Out == [there |-> FALSE, size |-> 0, tags |-> {}]
Init == e = [p \in P |-> Out] /\ idx = [t \in T |-> {}] /\ sum = 0
Many(f) == Cardinality({p \in P : f[p].there})
Size(f, v) == (IF "p1" \in v /\ f["p1"].there THEN f["p1"].size ELSE 0) + (IF "p2" \in v /\ f["p2"].there THEN f["p2"].size ELSE 0) + (IF "p3" \in v /\ f["p3"].there THEN f["p3"].size ELSE 0)
Old(f, i, s, p) == IF ~f[p].there THEN [e |-> f, idx |-> i, sum |-> s] ELSE [e |-> [f EXCEPT ![p] = Out], idx |-> [t \in T |-> i[t] \ {p}], sum |-> s - f[p].size]
Without(f, i, s, v) == LET g == [q \in P |-> IF q \in v THEN Out ELSE f[q]] IN [e |-> g, idx |-> [t \in T |-> i[t] \ v], sum |-> s - Size(f, v)]
Put(p, n, g) == LET o == Old(e, idx, sum, p) IN
  IF Many(o.e) < 2 /\ o.sum + n <= Max THEN
    /\ e' = [o.e EXCEPT ![p] = [there |-> TRUE, size |-> n, tags |-> g]]
    /\ idx' = [t \in T |-> IF t \in g THEN o.idx[t] \cup {p} ELSE o.idx[t]]
    /\ sum' = o.sum + n
  ELSE \E v \in SUBSET {q \in P : o.e[q].there} :
    /\ v # {}
    /\ LET w == Without(o.e, o.idx, o.sum, v) IN
         /\ Many(w.e) < 2
         /\ w.sum + n <= Max
         /\ e' = [w.e EXCEPT ![p] = [there |-> TRUE, size |-> n, tags |-> g]]
         /\ idx' = [t \in T |-> IF t \in g THEN w.idx[t] \cup {p} ELSE w.idx[t]]
         /\ sum' = w.sum + n
Next == \E p \in P, n \in 1..3, g \in SUBSET T : Put(p, n, g)
Inv == sum = Size(e, P) /\ sum <= Max /\ \A t \in T : idx[t] = {p \in P : e[p].there /\ t \in e[p].tags}
====
