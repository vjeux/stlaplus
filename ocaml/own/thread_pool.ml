(* The threads for system calls that can take long, in place of lib_eio/unix/thread_pool.ml in eio 1.7 (Copyright (C) 2021
   Anil Madhavapeddy and others, ISC license, see packages/eio/LICENSE.md): the calls run at once, in the thread of the
   program. What it uses them for, opening files and directories, does not take long. *)

type t = unit
type _ Effect.t += Run_in_systhread : (unit -> 'a) -> (('a, Eio.Exn.with_bt) result * t) Effect.t

let create ~sleep_q:(_ : Eio_utils.Zzz.t) = ()
let run () fn = fn ()

let submit () ~ctx ~enqueue fn =
  match Eio.Private.Fiber_context.get_error ctx with
  | Some e -> enqueue (Error (e, Eio.Exn.empty_backtrace))
  | None ->
      enqueue
        (try Ok (fn ())
         with exn ->
           let bt = Printexc.get_raw_backtrace () in
           Error (exn, bt))

let run_in_systhread ?(label = "systhread") fn =
  Eio.Private.Trace.suspend_fiber label;
  let r, () = Effect.perform (Run_in_systhread fn) in
  match r with Ok x -> x | Error (ex, bt) -> Printexc.raise_with_backtrace ex bt
