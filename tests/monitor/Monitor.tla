---- MODULE Monitor ----
(* How threads wait for a monitor, as in runtime/thread.blood: `enterSlow`, `arrived`, `exitSlow` and `wake`. Each step is one access to memory that others see. A thread enters some monitor and leaves it, `Rounds` times. *)
(* Left out: how often a thread tries before it goes to the queue, here it can do that at any time. And a look at the word of a monitor with a compare-and-swap behind it is one step, because that fails if anything has changed. *)
(* All objects are in one queue, which is the hardest case. `mark` is `coming` there: the object that somebody was woken for who has not taken its monitor yet. `Mistake` puts one into it, and then an error has to come: *)
(*   "looks before"   who was woken looks at the owner first and then takes his mark away; "stays marked"   he goes back to the queue and leaves it there; *)
(*   "asks first"     who leaves looks at the mark before he gives the monitor up;          "marks nobody"   he leaves a mark although nobody waits; *)
(*   "overtakes"      who was woken takes his mark away and looks at the owner, but the others see the first only some time after the second. No processor of ours does that, but QEMU does when it runs a program for ARM on x86-64. *)
EXTENDS Naturals, Sequences
CONSTANTS Threads, Objects, Rounds, Mistake
VARIABLES owner, waiters, lock, queue, mark, gate, pc, obj, called, wake, more, left, late
vars == <<owner, waiters, lock, queue, mark, gate, pc, obj, called, wake, more, left, late>>
None == 0

Init == /\ owner = [o \in Objects |-> None] /\ waiters = [o \in Objects |-> FALSE] /\ lock = None /\ queue = <<>> /\ mark = None /\ gate = [t \in Threads |-> 0] /\ pc = [t \in Threads |-> "idle"]
        /\ obj \in [Threads -> Objects] /\ called = [t \in Threads |-> FALSE] /\ wake = [t \in Threads |-> None] /\ more = [t \in Threads |-> FALSE] /\ left = [t \in Threads |-> Rounds]
        /\ late = [t \in Threads |-> FALSE]

To(t, p) == pc' = [pc EXCEPT ![t] = p]
Begin(t) == /\ pc[t] = "idle" /\ left[t] > 0 /\ \E o \in Objects : obj' = [obj EXCEPT ![t] = o]
            /\ left' = [left EXCEPT ![t] = @ - 1] /\ To(t, "try") /\ UNCHANGED <<owner, waiters, lock, queue, mark, gate, called, wake, more>>

\* enterSlow: takes the monitor if it is free, or goes to the queue
Take(t) == /\ pc[t] = "try" /\ owner[obj[t]] = None /\ owner' = [owner EXCEPT ![obj[t]] = t] /\ To(t, IF called[t] THEN "came" ELSE "inside") /\ UNCHANGED <<waiters, lock, queue, mark, gate, obj, called, wake, more, left>>
Came(t) == /\ pc[t] = "came" /\ To(t, IF mark = obj[t] THEN "came, marked" ELSE "here") /\ UNCHANGED <<owner, waiters, lock, queue, mark, gate, obj, called, wake, more, left>>
Came2(t) == /\ pc[t] = "came, marked" /\ mark' = None /\ To(t, "here") /\ UNCHANGED <<owner, waiters, lock, queue, gate, obj, called, wake, more, left>>
Here(t) == /\ pc[t] = "here" /\ called' = [called EXCEPT ![t] = FALSE] /\ To(t, "inside") /\ UNCHANGED <<owner, waiters, lock, queue, mark, gate, obj, wake, more, left>>
GiveUp(t) == /\ pc[t] = "try" /\ owner[obj[t]] # None /\ To(t, "lock") /\ UNCHANGED <<owner, waiters, lock, queue, mark, gate, obj, called, wake, more, left>>
Lock(t) == /\ pc[t] = "lock" /\ lock = None /\ lock' = t /\ To(t, IF Mistake = "looks before" \/ ~called[t] \/ Mistake = "stays marked" THEN "again" ELSE "clear") /\ UNCHANGED <<owner, waiters, queue, mark, gate, obj, called, wake, more, left>>
Behind(t) == IF Mistake = "looks before" THEN "join" ELSE "again"
Clear(t) == /\ pc[t] = "clear" /\ (IF mark = obj[t] THEN To(t, "clear, marked") /\ UNCHANGED called ELSE To(t, Behind(t)) /\ called' = [called EXCEPT ![t] = FALSE]) /\ UNCHANGED <<owner, waiters, lock, queue, mark, gate, obj, wake, more, left>>
Clear2(t) == /\ pc[t] = "clear, marked" /\ Mistake # "overtakes" /\ mark' = None /\ called' = [called EXCEPT ![t] = FALSE] /\ To(t, Behind(t)) /\ UNCHANGED <<owner, waiters, lock, queue, gate, obj, wake, more, left>>
\* The mark is on its way, and he goes on; and it arrives.
Later(t) == /\ pc[t] = "clear, marked" /\ Mistake = "overtakes" /\ late' = [late EXCEPT ![t] = TRUE] /\ called' = [called EXCEPT ![t] = FALSE] /\ To(t, Behind(t)) /\ UNCHANGED <<owner, waiters, lock, queue, mark, gate, obj, wake, more, left>>
Arrives(t) == /\ late[t] /\ late' = [late EXCEPT ![t] = FALSE] /\ mark' = None /\ UNCHANGED <<owner, waiters, lock, queue, gate, pc, obj, called, wake, more, left>>
Again(t) == /\ pc[t] = "again" /\ IF owner[obj[t]] = None THEN To(t, "back") /\ UNCHANGED waiters ELSE waiters' = [waiters EXCEPT ![obj[t]] = TRUE] /\ To(t, IF Mistake = "looks before" /\ called[t] THEN "clear" ELSE "join")
            /\ UNCHANGED <<owner, lock, queue, mark, gate, obj, called, wake, more, left>>
Back(t) == /\ pc[t] = "back" /\ lock' = None /\ To(t, "try") /\ UNCHANGED <<owner, waiters, queue, mark, gate, obj, called, wake, more, left>>
Join(t) == /\ pc[t] = "join" /\ queue' = Append(queue, t) /\ To(t, "unlock") /\ UNCHANGED <<owner, waiters, lock, mark, gate, obj, called, wake, more, left>>
Unlock(t) == /\ pc[t] = "unlock" /\ lock' = None /\ To(t, "sleep") /\ UNCHANGED <<owner, waiters, queue, mark, gate, obj, called, wake, more, left>>
Sleep(t) == /\ pc[t] = "sleep" /\ gate[t] > 0 /\ gate' = [gate EXCEPT ![t] = @ - 1] /\ called' = [called EXCEPT ![t] = TRUE] /\ To(t, "try") /\ UNCHANGED <<owner, waiters, lock, queue, mark, obj, wake, more, left>>

\* exit and exitSlow: gives the monitor up, and goes on to `wake` if somebody waits
Exit(t) == /\ pc[t] = "inside" /\ IF Mistake = "asks first" /\ waiters[obj[t]] THEN To(t, "ask") /\ UNCHANGED owner ELSE owner' = [owner EXCEPT ![obj[t]] = None] /\ To(t, IF waiters[obj[t]] THEN "look" ELSE "idle")
           /\ UNCHANGED <<waiters, lock, queue, mark, gate, obj, called, wake, more, left>>
Ask(t) == /\ pc[t] = "ask" /\ To(t, IF mark = obj[t] THEN "free and go" ELSE "free") /\ UNCHANGED <<owner, waiters, lock, queue, mark, gate, obj, called, wake, more, left>>
Free(t) == /\ pc[t] \in {"free", "free and go"} /\ owner' = [owner EXCEPT ![obj[t]] = None] /\ To(t, IF pc[t] = "free" THEN "look" ELSE "idle") /\ UNCHANGED <<waiters, lock, queue, mark, gate, obj, called, wake, more, left>>
Look(t) == /\ pc[t] = "look" /\ To(t, IF mark = obj[t] THEN "idle" ELSE "lock2") /\ UNCHANGED <<owner, waiters, lock, queue, mark, gate, obj, called, wake, more, left>>
Lock2(t) == /\ pc[t] = "lock2" /\ lock = None /\ lock' = t /\ To(t, "pick") /\ UNCHANGED <<owner, waiters, queue, mark, gate, obj, called, wake, more, left>>
For(o) == {i \in 1..Len(queue) : obj[queue[i]] = o}
Pick(t) == /\ pc[t] = "pick" /\ LET s == For(obj[t]) IN IF s = {} THEN wake' = [wake EXCEPT ![t] = None] /\ more' = [more EXCEPT ![t] = FALSE] /\ UNCHANGED queue
                                ELSE LET i == CHOOSE i \in s : \A j \in s : i <= j IN wake' = [wake EXCEPT ![t] = queue[i]] /\ more' = [more EXCEPT ![t] = s # {i}] /\ queue' = SubSeq(queue, 1, i - 1) \o SubSeq(queue, i + 1, Len(queue))
           /\ To(t, "mark") /\ UNCHANGED <<owner, waiters, lock, mark, gate, obj, called, left>>
Mark(t) == /\ pc[t] = "mark" /\ mark' = (IF wake[t] = None /\ Mistake # "marks nobody" THEN mark ELSE obj[t]) /\ To(t, "bit") /\ UNCHANGED <<owner, waiters, lock, queue, gate, obj, called, wake, more, left>>
Bit(t) == /\ pc[t] = "bit" /\ waiters' = (IF more[t] THEN waiters ELSE [waiters EXCEPT ![obj[t]] = FALSE]) /\ To(t, "unlock2") /\ UNCHANGED <<owner, lock, queue, mark, gate, obj, called, wake, more, left>>
Unlock2(t) == /\ pc[t] = "unlock2" /\ lock' = None /\ To(t, IF wake[t] = None THEN "idle" ELSE "open") /\ UNCHANGED <<owner, waiters, queue, mark, gate, obj, called, wake, more, left>>
Open(t) == /\ pc[t] = "open" /\ gate' = [gate EXCEPT ![wake[t]] = @ + 1] /\ wake' = [wake EXCEPT ![t] = None] /\ To(t, "idle") /\ UNCHANGED <<owner, waiters, lock, queue, mark, obj, called, more, left>>

\* While his mark is on its way, he can read, but what he writes comes behind it.
Step(t) == \/ (Begin(t) \/ Take(t) \/ Came(t) \/ Came2(t) \/ Here(t) \/ GiveUp(t) \/ Lock(t) \/ Clear(t) \/ Clear2(t) \/ Again(t) \/ Back(t) \/ Join(t) \/ Unlock(t) \/ Sleep(t) \/ Exit(t) \/ Ask(t) \/ Free(t) \/ Look(t) \/ Lock2(t) \/ Pick(t) \/ Mark(t) \/ Bit(t) \/ Unlock2(t) \/ Open(t)) /\ UNCHANGED late /\ (late[t] => UNCHANGED <<owner, waiters, lock, queue, mark, gate>>)
           \/ Later(t) \/ Arrives(t)
Done == \A t \in Threads : pc[t] = "idle" /\ left[t] = 0 /\ ~late[t]
Next == (\E t \in Threads : Step(t)) \/ (Done /\ UNCHANGED vars)
Spec == Init /\ [][Next]_vars /\ \A t \in Threads : WF_vars(Step(t))

\* One thread at most is inside of a monitor, and it is the owner.
Alone == \A t \in Threads : pc[t] \in {"inside", "came", "came, marked", "here", "free", "free and go", "ask"} => owner[obj[t]] = t
\* If a monitor is marked, somebody who was woken for it is on the way: he has not got it yet, or he has and did not say so yet.
Marked == mark # None => \E t \in Threads : obj[t] = mark /\ (called[t] \/ gate[t] > 0 \/ \E u \in Threads : wake[u] = t)
\* Nobody opens a gate twice.
Once == \A t \in Threads : gate[t] <= 1
\* All get through. Without this, a thread would sleep while nobody is there to wake it.
Ends == <>Done
====
