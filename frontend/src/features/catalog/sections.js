import { catalogApi } from '../../api/index.js'
import ModuleSkillsModal from '../skills/ModuleSkillsModal.jsx'
import ModuleDetailsModal from './ModuleDetailsModal.jsx'

/** Each catalog tab is described by data; CatalogSection renders all of them. */
export const SECTIONS = [
  {
    id: 'modules', title: 'Modules', singular: 'module', api: catalogApi.modules,
    columns: [{ key: 'name', label: 'Module' }, { key: 'type', label: 'Training type' }, { key: 'description', label: 'Description' }],
    fields: [
      { name: 'name', label: 'Name', required: true, maxLength: 200 },
      { name: 'typeId', label: 'Training type', type: 'type', required: true },
      { name: 'description', label: 'Description', type: 'textarea', maxLength: 1000 },
    ],
    hasActive: true,
    cards: true,
    details: ModuleDetailsModal,
    extraAction: { label: 'Skills', describe: (name) => `Skills taught by ${name}`, Dialog: ModuleSkillsModal },
  },
  {
    id: 'types', title: 'Training types', singular: 'training type', api: catalogApi.trainingTypes,
    columns: [{ key: 'name', label: 'Type' }, { key: 'description', label: 'Description' }],
    fields: [
      { name: 'name', label: 'Name', required: true, maxLength: 100 },
      { name: 'description', label: 'Description', type: 'textarea', maxLength: 500 },
    ],
    hasActive: true,
  },
  {
    id: 'instructors', title: 'Instructors', singular: 'instructor', api: catalogApi.instructors,
    columns: [{ key: 'name', label: 'Instructor' }, { key: 'organization', label: 'Organisation' }, { key: 'email', label: 'Email', adminOnly: true }],
    fields: [
      { name: 'name', label: 'Name', required: true, maxLength: 150 },
      { name: 'organization', label: 'Organisation', maxLength: 200 },
      { name: 'email', label: 'Email', type: 'email', maxLength: 254 },
    ],
    hasActive: true,
  },
  {
    id: 'departments', title: 'Departments', singular: 'department', api: catalogApi.departments,
    columns: [{ key: 'name', label: 'Department' }, { key: 'description', label: 'Description' }],
    fields: [
      { name: 'name', label: 'Name', required: true, maxLength: 100 },
      { name: 'description', label: 'Description', type: 'textarea', maxLength: 500 },
    ],
    hasActive: false,
  },
  {
    id: 'job-roles', title: 'Job roles', singular: 'job role', api: catalogApi.jobRoles,
    columns: [{ key: 'name', label: 'Job role' }, { key: 'description', label: 'Description' }],
    fields: [
      { name: 'name', label: 'Name', required: true, maxLength: 100 },
      { name: 'description', label: 'Description', type: 'textarea', maxLength: 500 },
    ],
    hasActive: true,
  },
  {
    id: 'skills', title: 'Skills', singular: 'skill', api: catalogApi.skills,
    columns: [{ key: 'name', label: 'Skill' }, { key: 'category', label: 'Category' }, { key: 'description', label: 'Description' }],
    fields: [
      { name: 'name', label: 'Name', required: true, maxLength: 100 },
      { name: 'category', label: 'Category', maxLength: 100 },
      { name: 'description', label: 'Description', type: 'textarea', maxLength: 500 },
    ],
    hasActive: true,
  },
]
