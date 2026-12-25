-------------------------------- MODULE Stop --------------------------------
(***************************************************************************)
(* How a search that keeps its states in a store of its own stops, with    *)
(* one worker.  TLC's queue writes full buffers to the disk with a thread  *)
(* that ends with `finishAll`; what comes later may be lost.  So all open  *)
(* states have to be in TLC's queue before that.  A timer may stop the     *)
(* search at any time, the main thread writes checkpoints, and an action   *)
(* itself may stop the search (TLCSet("exit", TRUE)).                      *)
(***************************************************************************)
EXTENDS Naturals, Sequences, FiniteSets, TLC

CONSTANTS Work,       \* so many states can be found in all
          Checkpoints \* so many checkpoints does the main thread want

(* --algorithm Stop {
variables
  open = 1, found = 1,        \* states that somebody has to do; all states found so far
  where = "tlc",              \* who has the open states: "tlc", "store", or "between" while they move
  lock = 0,                   \* the monitor of the queue
  suspended = FALSE, finished = FALSE,
  stop = FALSE, finish = FALSE, waiting = FALSE,  \* TLC's queue: its flags, and that the worker waits in it
  late = FALSE,               \* open states came into TLC's queue after its end
  over = FALSE,               \* the worker has ended
  inside = FALSE;             \* the worker does a state

define {
  \* A checkpoint and the end of the search need all open states in TLC's queue.
  Complete == where = "tlc" /\ ~late
}

\* `finishAll` of the queue that TLC sees. Only the worker ends TLC's own queue as long as there is a store.
procedure finishAll() {
F1: await lock = 0; finished := TRUE;
    if (where # "tlc" /\ self # 1) { return; }; \* the worker does it
F2: if (where = "store" /\ (open > 0 \/ inside)) { call leave(); };
F3: finish := TRUE; return;
}
procedure leave() {
L1: where := "between";
L2: if (finish /\ open > 0) { late := TRUE; };
    await lock = 0; where := "tlc";
L3: if (finished) { finish := TRUE; };
    return;
}

process (worker = 1) {
W1: while (TRUE) {
      \* Between two states: maybe the store takes over.
      if (where = "tlc") {
        either {
    E1:   await lock = 0; lock := 1;
    E2:   if (suspended \/ finished \/ open = 0) { lock := 0; }
          else {
            where := "between";
    E3:     assert ~stop /\ ~finish; \* TLC's queue gives all of its states
            where := "store"; lock := 0;
          };
        } or { skip; };
      };
  S1: if (where = "store" /\ open > 0 /\ (suspended \/ finished)) { call leave(); };
  D1: if (where = "store" /\ open > 0) { open := open - 1; inside := TRUE; }
      else {
        \* TLC's `sDequeue`: nothing after the end, it waits while it is stopped, and it gives nothing if nobody has anything.
    D2: if (finish) { goto Last; }
        else if (where = "store" \/ open = 0) { goto Last; }
        else if (stop) { waiting := TRUE; D3: await ~stop \/ finish; waiting := FALSE; goto D2; }
        else { open := open - 1; inside := TRUE; };
      };
  N1: \* The next states of this one.
      either { if (found < Work) { found := found + 1; open := open + 1; }; }
      or { skip; }
      or { call finishAll(); }; \* an action stops the search
  N2: either { if (found < Work) { found := found + 1; open := open + 1; }; } or { skip; };
      inside := FALSE;
    };
Last:
    call finishAll();
End: over := TRUE;
}

process (main = 2)
variables left = Checkpoints;
{
M1: while (left > 0 /\ ~over) {
      left := left - 1;
  M2: await lock = 0; suspended := TRUE;
  M3: if (finish) { goto M7; } else { stop := TRUE; };
  M4: await waiting \/ finish \/ over;
  M5: if (~finish) {
        assert Complete /\ ~inside; \* a checkpoint
      };
  M6: await lock = 0; suspended := FALSE; stop := FALSE;
    };
M7: await over;
    \* At the end TLC may write a checkpoint if states are open; it asks the store for them.
    if (open > 0) {
      if (where = "store") { call leave(); };
  M8: assert Complete;
    };
}

process (timer = 3) {
T1: either { call finishAll(); } or { skip; };
}
} *)
\* BEGIN TRANSLATION (chksum(pcal) = "62280436" /\ chksum(tla) = "309d633a")
VARIABLES pc, open, found, where, lock, suspended, finished, stop, finish, 
          waiting, late, over, inside, stack

(* define statement *)
Complete == where = "tlc" /\ ~late

VARIABLE left

vars == << pc, open, found, where, lock, suspended, finished, stop, finish, 
           waiting, late, over, inside, stack, left >>

ProcSet == {1} \cup {2} \cup {3}

Init == (* Global variables *)
        /\ open = 1
        /\ found = 1
        /\ where = "tlc"
        /\ lock = 0
        /\ suspended = FALSE
        /\ finished = FALSE
        /\ stop = FALSE
        /\ finish = FALSE
        /\ waiting = FALSE
        /\ late = FALSE
        /\ over = FALSE
        /\ inside = FALSE
        (* Process main *)
        /\ left = Checkpoints
        /\ stack = [self \in ProcSet |-> << >>]
        /\ pc = [self \in ProcSet |-> CASE self = 1 -> "W1"
                                        [] self = 2 -> "M1"
                                        [] self = 3 -> "T1"]

F1(self) == /\ pc[self] = "F1"
            /\ lock = 0
            /\ finished' = TRUE
            /\ IF where # "tlc" /\ self # 1
                  THEN /\ pc' = [pc EXCEPT ![self] = Head(stack[self]).pc]
                       /\ stack' = [stack EXCEPT ![self] = Tail(stack[self])]
                  ELSE /\ pc' = [pc EXCEPT ![self] = "F2"]
                       /\ stack' = stack
            /\ UNCHANGED << open, found, where, lock, suspended, stop, finish, 
                            waiting, late, over, inside, left >>

F2(self) == /\ pc[self] = "F2"
            /\ IF where = "store" /\ (open > 0 \/ inside)
                  THEN /\ stack' = [stack EXCEPT ![self] = << [ procedure |->  "leave",
                                                                pc        |->  "F3" ] >>
                                                            \o stack[self]]
                       /\ pc' = [pc EXCEPT ![self] = "L1"]
                  ELSE /\ pc' = [pc EXCEPT ![self] = "F3"]
                       /\ stack' = stack
            /\ UNCHANGED << open, found, where, lock, suspended, finished, 
                            stop, finish, waiting, late, over, inside, left >>

F3(self) == /\ pc[self] = "F3"
            /\ finish' = TRUE
            /\ pc' = [pc EXCEPT ![self] = Head(stack[self]).pc]
            /\ stack' = [stack EXCEPT ![self] = Tail(stack[self])]
            /\ UNCHANGED << open, found, where, lock, suspended, finished, 
                            stop, waiting, late, over, inside, left >>

finishAll(self) == F1(self) \/ F2(self) \/ F3(self)

L1(self) == /\ pc[self] = "L1"
            /\ where' = "between"
            /\ pc' = [pc EXCEPT ![self] = "L2"]
            /\ UNCHANGED << open, found, lock, suspended, finished, stop, 
                            finish, waiting, late, over, inside, stack, left >>

L2(self) == /\ pc[self] = "L2"
            /\ IF finish /\ open > 0
                  THEN /\ late' = TRUE
                  ELSE /\ TRUE
                       /\ late' = late
            /\ lock = 0
            /\ where' = "tlc"
            /\ pc' = [pc EXCEPT ![self] = "L3"]
            /\ UNCHANGED << open, found, lock, suspended, finished, stop, 
                            finish, waiting, over, inside, stack, left >>

L3(self) == /\ pc[self] = "L3"
            /\ IF finished
                  THEN /\ finish' = TRUE
                  ELSE /\ TRUE
                       /\ UNCHANGED finish
            /\ pc' = [pc EXCEPT ![self] = Head(stack[self]).pc]
            /\ stack' = [stack EXCEPT ![self] = Tail(stack[self])]
            /\ UNCHANGED << open, found, where, lock, suspended, finished, 
                            stop, waiting, late, over, inside, left >>

leave(self) == L1(self) \/ L2(self) \/ L3(self)

W1 == /\ pc[1] = "W1"
      /\ IF where = "tlc"
            THEN /\ \/ /\ pc' = [pc EXCEPT ![1] = "E1"]
                    \/ /\ TRUE
                       /\ pc' = [pc EXCEPT ![1] = "S1"]
            ELSE /\ pc' = [pc EXCEPT ![1] = "S1"]
      /\ UNCHANGED << open, found, where, lock, suspended, finished, stop, 
                      finish, waiting, late, over, inside, stack, left >>

S1 == /\ pc[1] = "S1"
      /\ IF where = "store" /\ open > 0 /\ (suspended \/ finished)
            THEN /\ stack' = [stack EXCEPT ![1] = << [ procedure |->  "leave",
                                                       pc        |->  "D1" ] >>
                                                   \o stack[1]]
                 /\ pc' = [pc EXCEPT ![1] = "L1"]
            ELSE /\ pc' = [pc EXCEPT ![1] = "D1"]
                 /\ stack' = stack
      /\ UNCHANGED << open, found, where, lock, suspended, finished, stop, 
                      finish, waiting, late, over, inside, left >>

D1 == /\ pc[1] = "D1"
      /\ IF where = "store" /\ open > 0
            THEN /\ open' = open - 1
                 /\ inside' = TRUE
                 /\ pc' = [pc EXCEPT ![1] = "N1"]
            ELSE /\ pc' = [pc EXCEPT ![1] = "D2"]
                 /\ UNCHANGED << open, inside >>
      /\ UNCHANGED << found, where, lock, suspended, finished, stop, finish, 
                      waiting, late, over, stack, left >>

D2 == /\ pc[1] = "D2"
      /\ IF finish
            THEN /\ pc' = [pc EXCEPT ![1] = "Last"]
                 /\ UNCHANGED << open, waiting, inside >>
            ELSE /\ IF where = "store" \/ open = 0
                       THEN /\ pc' = [pc EXCEPT ![1] = "Last"]
                            /\ UNCHANGED << open, waiting, inside >>
                       ELSE /\ IF stop
                                  THEN /\ waiting' = TRUE
                                       /\ pc' = [pc EXCEPT ![1] = "D3"]
                                       /\ UNCHANGED << open, inside >>
                                  ELSE /\ open' = open - 1
                                       /\ inside' = TRUE
                                       /\ pc' = [pc EXCEPT ![1] = "N1"]
                                       /\ UNCHANGED waiting
      /\ UNCHANGED << found, where, lock, suspended, finished, stop, finish, 
                      late, over, stack, left >>

D3 == /\ pc[1] = "D3"
      /\ ~stop \/ finish
      /\ waiting' = FALSE
      /\ pc' = [pc EXCEPT ![1] = "D2"]
      /\ UNCHANGED << open, found, where, lock, suspended, finished, stop, 
                      finish, late, over, inside, stack, left >>

N1 == /\ pc[1] = "N1"
      /\ \/ /\ IF found < Work
                  THEN /\ found' = found + 1
                       /\ open' = open + 1
                  ELSE /\ TRUE
                       /\ UNCHANGED << open, found >>
            /\ pc' = [pc EXCEPT ![1] = "N2"]
            /\ stack' = stack
         \/ /\ TRUE
            /\ pc' = [pc EXCEPT ![1] = "N2"]
            /\ UNCHANGED <<open, found, stack>>
         \/ /\ stack' = [stack EXCEPT ![1] = << [ procedure |->  "finishAll",
                                                  pc        |->  "N2" ] >>
                                              \o stack[1]]
            /\ pc' = [pc EXCEPT ![1] = "F1"]
            /\ UNCHANGED <<open, found>>
      /\ UNCHANGED << where, lock, suspended, finished, stop, finish, waiting, 
                      late, over, inside, left >>

N2 == /\ pc[1] = "N2"
      /\ \/ /\ IF found < Work
                  THEN /\ found' = found + 1
                       /\ open' = open + 1
                  ELSE /\ TRUE
                       /\ UNCHANGED << open, found >>
         \/ /\ TRUE
            /\ UNCHANGED <<open, found>>
      /\ inside' = FALSE
      /\ pc' = [pc EXCEPT ![1] = "W1"]
      /\ UNCHANGED << where, lock, suspended, finished, stop, finish, waiting, 
                      late, over, stack, left >>

E1 == /\ pc[1] = "E1"
      /\ lock = 0
      /\ lock' = 1
      /\ pc' = [pc EXCEPT ![1] = "E2"]
      /\ UNCHANGED << open, found, where, suspended, finished, stop, finish, 
                      waiting, late, over, inside, stack, left >>

E2 == /\ pc[1] = "E2"
      /\ IF suspended \/ finished \/ open = 0
            THEN /\ lock' = 0
                 /\ pc' = [pc EXCEPT ![1] = "S1"]
                 /\ where' = where
            ELSE /\ where' = "between"
                 /\ pc' = [pc EXCEPT ![1] = "E3"]
                 /\ lock' = lock
      /\ UNCHANGED << open, found, suspended, finished, stop, finish, waiting, 
                      late, over, inside, stack, left >>

E3 == /\ pc[1] = "E3"
      /\ Assert(~stop /\ ~finish, 
                "Failure of assertion at line 55, column 13.")
      /\ where' = "store"
      /\ lock' = 0
      /\ pc' = [pc EXCEPT ![1] = "S1"]
      /\ UNCHANGED << open, found, suspended, finished, stop, finish, waiting, 
                      late, over, inside, stack, left >>

Last == /\ pc[1] = "Last"
        /\ stack' = [stack EXCEPT ![1] = << [ procedure |->  "finishAll",
                                              pc        |->  "End" ] >>
                                          \o stack[1]]
        /\ pc' = [pc EXCEPT ![1] = "F1"]
        /\ UNCHANGED << open, found, where, lock, suspended, finished, stop, 
                        finish, waiting, late, over, inside, left >>

End == /\ pc[1] = "End"
       /\ over' = TRUE
       /\ pc' = [pc EXCEPT ![1] = "Done"]
       /\ UNCHANGED << open, found, where, lock, suspended, finished, stop, 
                       finish, waiting, late, inside, stack, left >>

worker == W1 \/ S1 \/ D1 \/ D2 \/ D3 \/ N1 \/ N2 \/ E1 \/ E2 \/ E3 \/ Last
             \/ End

M1 == /\ pc[2] = "M1"
      /\ IF left > 0 /\ ~over
            THEN /\ left' = left - 1
                 /\ pc' = [pc EXCEPT ![2] = "M2"]
            ELSE /\ pc' = [pc EXCEPT ![2] = "M7"]
                 /\ left' = left
      /\ UNCHANGED << open, found, where, lock, suspended, finished, stop, 
                      finish, waiting, late, over, inside, stack >>

M2 == /\ pc[2] = "M2"
      /\ lock = 0
      /\ suspended' = TRUE
      /\ pc' = [pc EXCEPT ![2] = "M3"]
      /\ UNCHANGED << open, found, where, lock, finished, stop, finish, 
                      waiting, late, over, inside, stack, left >>

M3 == /\ pc[2] = "M3"
      /\ IF finish
            THEN /\ pc' = [pc EXCEPT ![2] = "M7"]
                 /\ stop' = stop
            ELSE /\ stop' = TRUE
                 /\ pc' = [pc EXCEPT ![2] = "M4"]
      /\ UNCHANGED << open, found, where, lock, suspended, finished, finish, 
                      waiting, late, over, inside, stack, left >>

M4 == /\ pc[2] = "M4"
      /\ waiting \/ finish \/ over
      /\ pc' = [pc EXCEPT ![2] = "M5"]
      /\ UNCHANGED << open, found, where, lock, suspended, finished, stop, 
                      finish, waiting, late, over, inside, stack, left >>

M5 == /\ pc[2] = "M5"
      /\ IF ~finish
            THEN /\ Assert(Complete /\ ~inside, 
                           "Failure of assertion at line 90, column 9.")
            ELSE /\ TRUE
      /\ pc' = [pc EXCEPT ![2] = "M6"]
      /\ UNCHANGED << open, found, where, lock, suspended, finished, stop, 
                      finish, waiting, late, over, inside, stack, left >>

M6 == /\ pc[2] = "M6"
      /\ lock = 0
      /\ suspended' = FALSE
      /\ stop' = FALSE
      /\ pc' = [pc EXCEPT ![2] = "M1"]
      /\ UNCHANGED << open, found, where, lock, finished, finish, waiting, 
                      late, over, inside, stack, left >>

M7 == /\ pc[2] = "M7"
      /\ over
      /\ IF open > 0
            THEN /\ IF where = "store"
                       THEN /\ stack' = [stack EXCEPT ![2] = << [ procedure |->  "leave",
                                                                  pc        |->  "M8" ] >>
                                                              \o stack[2]]
                            /\ pc' = [pc EXCEPT ![2] = "L1"]
                       ELSE /\ pc' = [pc EXCEPT ![2] = "M8"]
                            /\ stack' = stack
            ELSE /\ pc' = [pc EXCEPT ![2] = "Done"]
                 /\ stack' = stack
      /\ UNCHANGED << open, found, where, lock, suspended, finished, stop, 
                      finish, waiting, late, over, inside, left >>

M8 == /\ pc[2] = "M8"
      /\ Assert(Complete, "Failure of assertion at line 98, column 7.")
      /\ pc' = [pc EXCEPT ![2] = "Done"]
      /\ UNCHANGED << open, found, where, lock, suspended, finished, stop, 
                      finish, waiting, late, over, inside, stack, left >>

main == M1 \/ M2 \/ M3 \/ M4 \/ M5 \/ M6 \/ M7 \/ M8

T1 == /\ pc[3] = "T1"
      /\ \/ /\ stack' = [stack EXCEPT ![3] = << [ procedure |->  "finishAll",
                                                  pc        |->  "Done" ] >>
                                              \o stack[3]]
            /\ pc' = [pc EXCEPT ![3] = "F1"]
         \/ /\ TRUE
            /\ pc' = [pc EXCEPT ![3] = "Done"]
            /\ stack' = stack
      /\ UNCHANGED << open, found, where, lock, suspended, finished, stop, 
                      finish, waiting, late, over, inside, left >>

timer == T1

(* Allow infinite stuttering to prevent deadlock on termination. *)
Terminating == /\ \A self \in ProcSet: pc[self] = "Done"
               /\ UNCHANGED vars

Next == worker \/ main \/ timer
           \/ (\E self \in ProcSet: finishAll(self) \/ leave(self))
           \/ Terminating

Spec == Init /\ [][Next]_vars

Termination == <>(\A self \in ProcSet: pc[self] = "Done")

\* END TRANSLATION 
=============================================================================
