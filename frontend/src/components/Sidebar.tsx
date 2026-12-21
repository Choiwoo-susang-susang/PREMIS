/*
 * 1220_이관용_전달받은 역할이 비지니스 역할과 시스템관리자에 따라 사이드 메뉴바 구분되어 나타나도록 구현
 * 1221_이관용_typescript로 변경
 */

import type { Role } from '../types/auth'
import type { Menu } from '../types/menu'
import { businessRoles } from '../constants/permissions'
import { Link } from 'react-router-dom'
import { adminMenus, businessMenus } from '../constants/menu'

function MenuList({ menus }: { menus: Menu[] }) {
  return (
    <ul>
      {menus.map((menu) => (
        <li key={menu.label}>
          {menu.children ? (
            <>
              {menu.label}
              <MenuList menus={menu.children} />
            </>
          ) : (
            <Link to={menu.path}>{menu.label}</Link>
          )}
        </li>
      ))}
    </ul>
  )
}

export default function Sidebar({ role }: { role: Role }) {
  let menus: Menu[]

  if (role === 'ADMIN') {
    menus = adminMenus
  } else if (businessRoles.includes(role)) {
    menus = businessMenus
  } else {
    return null
  }

  return (
    <nav>
      <MenuList menus={menus} />
    </nav>
  )
}
