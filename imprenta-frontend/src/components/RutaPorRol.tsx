import type { ReactNode } from "react";
import { Navigate, Outlet } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import type { Rol } from "../services/authService";

interface RutaPorRolProps {
  roles: readonly Rol[];
  children?: ReactNode;
}

const RutaPorRol = ({ roles, children }: RutaPorRolProps) => {
  const { user } = useAuth();

  if (!user || !roles.includes(user.rol)) {
    return <Navigate to="/calendario" replace />;
  }

  return children ?? <Outlet />;
};

export default RutaPorRol;
