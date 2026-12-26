---- MODULE OneOfAFew ----
(* Entries with one of a few values of different kinds. A row has the place of such a value in a list, and so have the registers of the code. Here is each operator on them: = with a value and between two lists, \in, fields,
   an index, EXCEPT, IF, sets and records made of them, and a set that is written in two ways. *)
EXTENDS Integers, Sequences, FiniteSets
CONSTANTS NIL, A, B
VARIABLES n, f, r, q, b, w, v
Recs == {[k |-> "x", to |-> A, c |-> 1], [k |-> "y", to |-> NIL, c |-> 2], [k |-> "y", to |-> B, c |-> 1], [k |-> "z", to |-> 3, c |-> 4]}
Init == n = 0 /\ f = [i \in 1..3 |-> NIL] /\ r = NIL /\ q = <<>> /\ b = {} /\ w = NIL /\ v = 0
Next == /\ n < 5 /\ n' = n + 1
        /\ \/ \E i \in 1..3, x \in {NIL, A, 1, 3} : f' = [f EXCEPT ![i] = IF @ = x THEN NIL ELSE x] /\ UNCHANGED <<r, q, b, w>>
                /\ v' = (IF f[i] = f[(i % 3) + 1] THEN 1 ELSE IF f[i] \in {1, 2, A} THEN 2 ELSE IF f[i] = f[2] THEN 3 ELSE 4)
           \/ \E m \in Recs : r' = m /\ UNCHANGED <<f, q, b, w>>
                /\ v' = (IF r = NIL THEN 5 ELSE r.c + (IF r.k = m.k THEN 10 ELSE 0) + (IF r.to = f[1] THEN 20 ELSE 0) + (IF r.to \in {A, 3} THEN 40 ELSE 0))
           \/ q' = (IF Len(q) < 2 THEN Append(q, IF n % 2 = 0 THEN NIL ELSE f[1]) ELSE <<f[2]>>) /\ UNCHANGED <<f, r, b, w>> /\ v' = (IF q # <<>> /\ Head(q) = f[1] THEN 6 ELSE Len(q))
           \/ b' = {f[1], f[2]} \cup (IF n > 2 THEN b ELSE {}) /\ UNCHANGED <<f, r, q, w>> /\ v' = Cardinality({f[i] : i \in 1..3}) + (IF f[3] \in b THEN 10 ELSE 0)
           \/ w' = (CASE n = 0 -> {1, 2} [] n = 1 -> 1..2 [] n = 2 -> A [] OTHER -> NIL) /\ UNCHANGED <<f, r, q, b>> /\ v' = (IF w = {1, 2} THEN 7 ELSE IF [k |-> f[1], to |-> f[2]] = [k |-> f[3], to |-> NIL] THEN 8 ELSE 9)
Inv == n < 5 \/ w # A \/ v # 3 \/ f[1] # 3
====
