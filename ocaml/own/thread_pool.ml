(* The threads for system calls that can take long, in place of lib_eio/unix/thread_pool.ml in eio 1.7 (Copyright (C) 2021
   Anil Madhavapeddy and others, ISC license, see packages/eio/LICENSE.md): the calls run at once, in the thread of the
   program. What it uses them for, opening files and directories, does not take long. But the fiber that wants the result
   gets it some rounds of the scheduler later, as if there was a thread that takes its time: what the other fibers can do
   goes first, for example send a message. *)

module Zzz = Eio_utils.Zzz

type t = Zzz.t
type _ Effect.t += Run_in_systhread : (unit -> 'a) -> (('a, Eio.Exn.with_bt) result * t) Effect.t

let rounds = 30
let create ~sleep_q = sleep_q
let run (_ : t) fn = fn ()

let submit t ~ctx ~enqueue fn =
  match Eio.Private.Fiber_context.get_error ctx with
  | Some e -> enqueue (Error (e, Eio.Exn.empty_backtrace))
  | None ->
      let result =
        try Ok (fn ())
        with exn ->
          let bt = Printexc.get_raw_backtrace () in
          Error (exn, bt)
      in
      (* The scheduler looks at the timers once in each round. *)
      let rec later n = ignore (Zzz.add t (Mtime_clock.now ()) (Fn (fun () -> if n = 0 then enqueue result else later (n - 1))) : Zzz.Key.t) in
      later rounds

let run_in_systhread ?(label = "systhread") fn =
  Eio.Private.Trace.suspend_fiber label;
  let r, _ = Effect.perform (Run_in_systhread fn) in
  match r with Ok x -> x | Error (ex, bt) -> Printexc.raise_with_backtrace ex bt
