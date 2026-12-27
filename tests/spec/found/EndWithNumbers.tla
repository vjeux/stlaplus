---- MODULE EndWithNumbers ----
\* After the error, ALIAS and POSTCONDITION show the numbers of states, and the trace: TLC takes both from its own files, which nobody has filled.
EXTENDS Integers, FiniteSets, TLC, TLCExt
VARIABLES x, y
Init == x \in 0..5 /\ y = 0
Next == \/ x < 30 /\ x' = x + 1 /\ y' = y
        \/ y < 30 /\ y' = y + 1 /\ x' = x
Inv == x + 2 * y # 41
Short == [x |-> x, sum |-> x + y, next |-> x' + y', level |-> TLCGet("level"), found |-> TLCGet("distinct"), left |-> TLCGet("queue")]
Post == PrintT(<<TLCGet("distinct"), TLCGet("queue"), TLCGet("generated"), TLCGet("diameter"), Cardinality(CounterExample.state)>>)
====
