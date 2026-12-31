------------------------------- MODULE LineMC -------------------------------
EXTENDS Line
\* All searches with so many states: how many new states each one has. They are numbered in the order in which they are found, so state k is there before anybody takes it.
Fits(f, n) == 1 + Sum(f, 0, n) = n /\ \A k \in 1 .. n - 1 : 1 + Sum(f, 0, k) > k
MCGraphs == UNION {{f \in [0 .. n - 1 -> 0 .. 3] : Fits(f, n)} : n \in {1, 3, 5}}
MCWorker == 1 .. 3
Three == 1 .. 3
Two == 1 .. 2
\* Nobody waits in vain is what TLC's search for a deadlock says. And no list is lost or taken twice:
Monitor == waiting \subseteq 1 .. joined /\ active <= joined /\ idle >= Cardinality(waiting \ (IF pc[1] = "Woken" THEN {1} ELSE {}))
Order == taken <= taken1 /\ taken1 <= begun /\ begun - taken1 <= Ring /\ first1 <= top1 /\ ready <= top1 /\ next <= top1
\* What is there is what belongs there: the list with this number begins where the one before it ends.
Right == busy => \A k \in taken1 .. begun - 1 : there[k % Ring] = k + 1 => from[k % Ring] < to[k % Ring] /\ (k = taken1 => from[k % Ring] <= first1 /\ first1 < to[k % Ring])
Finished == (\A x \in ProcSet : pc[x] = "Done") => failed \/ first1 = Cardinality(DOMAIN more)
=============================================================================
