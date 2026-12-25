(* What dune's build information says as long as the program has not been installed: no version. *)

module V1 = struct
  module Version = struct
    type t = string

    let to_string (x : t) = x
  end

  let version () : Version.t option = None
end
