---- MODULE ManyWaitInLittleMemory ----
\* Hundreds of thousands of states, and with a small heap there is no room for them. So the store hands all of them over to TLC while the memory is full: see `Small.java`, which gives it 16 to 40 MB. That took an array over all states, and the free memory lay in many pieces.
\* not through the disk
\* many states
EXTENDS Naturals
CONSTANT N
VARIABLES a, b, c, d
Init == a = 0 /\ b = 0 /\ c = 0 /\ d = 0
Next == \/ a < N /\ a' = a + 1 /\ UNCHANGED <<b, c, d>>
        \/ b < N /\ b' = b + 1 /\ UNCHANGED <<a, c, d>>
        \/ c < N /\ c' = c + 1 /\ UNCHANGED <<a, b, d>>
        \/ d < N /\ d' = d + 1 /\ UNCHANGED <<a, b, c>>
====
