---- MODULE FramesOfLocks ----
(* A lock is free with <<-1, -1, -1>> and else has its owner, a pair. The initial states only know the free one, and the invariant says what else is allowed. It has to be asked for all of that, not only for values that look like the first one: else the analysis
   takes it that nobody ever gets a lock, and all code is made once more as soon as somebody does. The same for records with other fields, and for a function in a function. *)
EXTENDS Integers
VARIABLES lock, last, deep
\* form of lock: (2 x sequence of 3 x -1..1)
\* form of deep: (2 x (sequence of 3 x -1..0, sequence of 3 x -1..1))
Rows == {0, 1}
Clients == {0} \X {0, 1}
Free == <<-1, -1, -1>>
Nobody == [none |-> TRUE]
Init == lock = [r \in Rows |-> Free] /\ last = Nobody /\ deep = [a \in Rows |-> [b \in Rows |-> Free]]
Take(c, r) == lock[r] = Free /\ lock' = [lock EXCEPT ![r] = c] /\ last' = [row |-> r, by |-> c] /\ deep' = [deep EXCEPT ![r][c[2]] = c]
Give(c, r) == lock[r] = c /\ lock' = [lock EXCEPT ![r] = Free] /\ last' = Nobody /\ deep' = [deep EXCEPT ![r][c[2]] = Free]
Next == \E c \in Clients, r \in Rows : Take(c, r) \/ Give(c, r)
Spec == Init /\ [][Next]_<<lock, last, deep>>
TypeOK == lock \in [Rows -> Clients \cup {Free}] /\ last \in [row : Rows, by : Clients] \cup {Nobody} /\ deep \in [Rows -> [Rows -> Clients \cup {Free}]]
====
