---- MODULE NoWords ----
\* compiler: -Dstla.compile.infer=false
\* A variable whose only value takes no words at all, between others that do. The loop over this set still has to come to its end after one member.
EXTENDS Integers, Sequences
VARIABLES a, b, c
Init == a \in 0..3 /\ b \in {<<>>} /\ c \in {[x \in {} |-> 0]} /\ (a # 2 \/ b = <<>>)
Next == FALSE /\ UNCHANGED <<a, b, c>>
====
