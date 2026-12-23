(* Chooses the backend of eio, in place of the package eio_main: there is only the one for POSIX. The original takes io_uring
   if the system has it; with EIO_BACKEND=posix it does the same as this. *)

let run ?config:_ fn =
  match Sys.getenv_opt "EIO_BACKEND" with
  | None | Some ("" | "posix") -> Eio_posix.run (fun env -> fn (env :> Eio_unix.Stdenv.base))
  | Some x -> Fmt.failwith "Unknown Eio backend %S (from $EIO_BACKEND)" x
