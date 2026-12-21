/*
 * 1220_이관용_전달받은 역할이 비지니스 역할과 시스템관리자에 따라 사이드 메뉴바 구분되어 나타나도록 구현
 */


import { Link } from 'react-router-dom'
import { adminMenus, businessMenus } from '../constants/menu'
import { businessRoles } from '../constants/permissions'



function MenuList({ menus }) {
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



export default function Sidebar({ role }) {
  let menus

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