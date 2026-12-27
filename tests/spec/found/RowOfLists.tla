---- MODULE RowOfLists ----
(* r has "b" and "c", q has "a", too. So "b" is the first value in the list of r and the second one in that of q. What stands behind the end of a sequence is 0 in the row, and it has to stay 0 when r goes into q: it must not become the place of "b". Else <<"b">> has one row when
   it comes from r and another one when it is written out, and the same state counts twice. *)
EXTENDS Integers, Sequences
VARIABLES q, r, n
\* form of q: sequence of 3 x one of 3
\* form of r: sequence of 3 x one of 2
Init == q = <<>> /\ r = <<>> /\ n = 0
Next == /\ n' = (n + 1) % 3
        /\ \/ Len(r) < 3 /\ r' = Append(r, IF n = 0 THEN "b" ELSE "c") /\ UNCHANGED q
           \/ r # <<>> /\ r' = Tail(r) /\ UNCHANGED q
           \/ q' = r /\ UNCHANGED r
           \/ q' = <<"b">> /\ UNCHANGED r
           \/ Len(q) < 3 /\ q' = Append(q, IF n = 1 THEN "a" ELSE "b") /\ UNCHANGED r
Inv == Len(q) < 5
====
